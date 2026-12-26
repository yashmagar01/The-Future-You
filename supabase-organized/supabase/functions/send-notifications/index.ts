// Supabase Edge Function: send-notifications
// Fallback worker to send pending email notifications
// Triggered by: Supabase Cron (every 15 minutes) or HTTP POST
// Use case: Sends emails for any completed recordings where notified = false

import { serve } from "https://deno.land/std@0.168.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const APP_BASE_URL = (Deno.env.get("APP_BASE_URL") ?? "https://the-future-you.vercel.app").replace(/\/+$/, "");
const MAX_NOTIFICATIONS_PER_RUN = 20;

interface Recording {
  id: string;
  user_id: string;
  title: string;
  status: string;
  notified: boolean;
  user_email?: string;
  user_name?: string;
  overall_score: number | null;
}

const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const ab = enc.encode(a);
  const bb = enc.encode(b);
  if (ab.length !== bb.length) return false;
  let diff = 0;
  for (let i = 0; i < ab.length; i++) {
    diff |= ab[i] ^ bb[i];
  }
  return diff === 0;
}

/**
 * Fetch completed recordings that haven't been notified
 */
async function fetchUnnotifiedRecordings(): Promise<Recording[]> {
  const { data, error } = await supabase
    .from("recordings")
    .select(`
      id,
      user_id,
      title,
      status,
      notified,
      feedback (
        overall_score
      )
    `)
    .eq("status", "completed")
    .eq("notified", false)
    .order("updated_at", { ascending: true })
    .limit(MAX_NOTIFICATIONS_PER_RUN);

  if (error) {
    console.error("Error fetching unnotified recordings:", error);
    return [];
  }

  if (!data || data.length === 0) {
    return [];
  }

  const recordingsWithUsers: Recording[] = [];

  for (const recording of data) {
    const { data: userData, error: userError } = await supabase.auth.admin.getUserById(
      recording.user_id
    );

    if (userError || !userData?.user?.email) {
      console.error(`Failed to fetch user ${recording.user_id}:`, userError);
      continue;
    }

    // Handle both array (1:many) and object (1:1 unique index) PostgREST feedback shapes.
    const rawFeedback = recording.feedback;
    const feedbackRow = Array.isArray(rawFeedback) ? rawFeedback[0] ?? null : rawFeedback ?? null;
    const overallScore =
      typeof feedbackRow?.overall_score === "number" && Number.isFinite(feedbackRow.overall_score)
        ? feedbackRow.overall_score
        : null;

    recordingsWithUsers.push({
      id: recording.id,
      user_id: recording.user_id,
      title: recording.title,
      status: recording.status,
      notified: recording.notified,
      user_email: userData.user.email,
      user_name:
        userData.user.user_metadata?.full_name ||
        userData.user.user_metadata?.name ||
        userData.user.email.split("@")[0],
      overall_score: overallScore,
    });
  }

  return recordingsWithUsers;
}

/**
 * Send completion email via send-email Edge Function
 */
async function sendCompletionEmail(recording: Recording): Promise<boolean> {
  try {
    const videoUrl = `${APP_BASE_URL}/dashboard/recordings/${encodeURIComponent(recording.id)}`;

    const response = await fetch(`${SUPABASE_URL.replace(/\/+$/, "")}/functions/v1/send-email`, {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${SUPABASE_SERVICE_ROLE_KEY}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        type: "completion",
        to: recording.user_email,
        name: recording.user_name,
        videoTitle: recording.title,
        videoUrl,
        overallScore: recording.overall_score,
      }),
    });

    if (!response.ok) {
      const errorText = await response.text();
      console.error(`Failed to send email for ${recording.id}:`, errorText);
      return false;
    }

    console.log(`Email sent for recording ${recording.id}`);
    return true;
  } catch (error) {
    console.error(`Error sending email for ${recording.id}:`, error);
    return false;
  }
}

/**
 * Mark recording as notified
 */
async function markAsNotified(recordingId: string): Promise<void> {
  const { error } = await supabase
    .from("recordings")
    .update({
      notified: true,
      updated_at: new Date().toISOString(),
    })
    .eq("id", recordingId);

  if (error) {
    console.error(`Error marking ${recordingId} as notified:`, error);
  }
}

/**
 * Main notification worker
 */
async function runNotificationWorker(): Promise<{ sent: number; failed: number }> {
  console.log("Notification Worker Started:", new Date().toISOString());

  const recordings = await fetchUnnotifiedRecordings();

  if (recordings.length === 0) {
    console.log("No pending notifications to send");
    return { sent: 0, failed: 0 };
  }

  console.log(`Found ${recordings.length} recording(s) to notify`);

  let sent = 0;
  let failed = 0;

  for (const recording of recordings) {
    const scoreLabel = recording.overall_score == null ? "not measured" : `${recording.overall_score}/100`;
    console.log(`Processing recording ${recording.id} (score: ${scoreLabel})`);

    const emailSent = await sendCompletionEmail(recording);

    if (emailSent) {
      await markAsNotified(recording.id);
      sent++;
    } else {
      failed++;
    }

    await new Promise((resolve) => setTimeout(resolve, 500));
  }

  console.log(`Notification Worker Completed: sent=${sent}, failed=${failed}`);
  return { sent, failed };
}

/**
 * HTTP Handler
 */
serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    // Fail closed when CRON_SECRET is unset or does not match.
    const cronSecret = Deno.env.get("CRON_SECRET")?.trim();
    if (!cronSecret) {
      return new Response(
        JSON.stringify({ error: "CRON_SECRET is not configured" }),
        { status: 503, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    const authHeader = req.headers.get("Authorization") ?? "";
    const expectedHeader = `Bearer ${cronSecret}`;
    if (!timingSafeEqual(authHeader, expectedHeader)) {
      return new Response(
        JSON.stringify({ error: "Unauthorized" }),
        { status: 401, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    const result = await runNotificationWorker();

    return new Response(
      JSON.stringify({
        success: true,
        ...result,
        timestamp: new Date().toISOString(),
      }),
      {
        status: 200,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      }
    );
  } catch (error) {
    console.error("Notification worker error:", error);
    const message = error instanceof Error ? error.message : String(error);
    return new Response(
      JSON.stringify({
        success: false,
        error: message,
        timestamp: new Date().toISOString(),
      }),
      {
        status: 500,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      }
    );
  }
});
