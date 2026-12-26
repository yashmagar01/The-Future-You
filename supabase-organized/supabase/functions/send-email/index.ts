// Supabase Edge Function: send-email
// Handles all email sending via Resend

import { serve } from "https://deno.land/std@0.168.0/http/server.ts";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const RESEND_API_KEY = Deno.env.get("RESEND_API_KEY");
const FROM_EMAIL = Deno.env.get("FROM_EMAIL") || "noreply@thefutureyou.app";
const FROM_NAME = Deno.env.get("FROM_NAME") || "The Future You";
const APP_BASE_URL = (Deno.env.get("APP_BASE_URL") || "https://the-future-you.vercel.app").replace(/\/+$/, "");

function escapeHtml(value: unknown): string {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function sanitizeHttpUrl(rawUrl: unknown, fallbackUrl: string): string {
  if (typeof rawUrl !== "string" || !rawUrl.trim()) return fallbackUrl;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol === "https:" || parsed.protocol === "http:") {
      return parsed.toString();
    }
  } catch {
    // Fall back to safe application URL
  }
  return fallbackUrl;
}

function generateConfirmationEmailHTML(confirmUrl: string, name?: string): string {
  const safeName = name ? escapeHtml(name) : "";
  const safeUrl = escapeHtml(sanitizeHttpUrl(confirmUrl, APP_BASE_URL));
  return `
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="UTF-8">
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px; }
        .header { text-align: center; padding: 40px; background: linear-gradient(135deg, #2dd4bf 0%, #0d9488 50%, #0284c7 100%); color: white; border-radius: 16px 16px 0 0; }
        .header h1 { margin: 0; font-size: 28px; }
        .content { padding: 40px 30px; background: #ffffff; border: 1px solid #e5e7eb; border-top: none; }
        .button { display: inline-block; padding: 16px 40px; background: #0d9488; color: white; text-decoration: none; border-radius: 50px; font-weight: 600; margin: 20px 0; }
        .button:hover { background: #0f766e; }
        .footer { text-align: center; padding: 20px; color: #6b7280; font-size: 14px; border-radius: 0 0 16px 16px; background: #f9fafb; border: 1px solid #e5e7eb; border-top: none; }
        .urgency { background: #fef3c7; border: 1px solid #fcd34d; padding: 12px 20px; border-radius: 8px; margin: 20px 0; text-align: center; }
      </style>
    </head>
    <body>
      <div class="header">
        <h1>Confirm Your Spot</h1>
      </div>
      <div class="content">
        ${safeName ? `<p>Hey ${safeName},</p>` : "<p>Hey there,</p>"}
        <p>Thanks for joining <strong>The Future You</strong> beta waitlist! You're one step away from becoming an early tester.</p>

        <div class="urgency">
          <strong>Beta signups close Dec 22nd</strong> — Limited spots available!
        </div>

        <p>Click below to confirm your email and secure your spot:</p>
        <div style="text-align: center;"><a href="${safeUrl}" class="button">Confirm My Spot</a></div>

        <p style="margin-top: 30px;">Once confirmed, you'll be eligible for early access invites as we roll out to testers in batches.</p>
        <p>— The Future You Team</p>
      </div>
      <div class="footer">
        <p style="color: #9ca3af; font-size: 12px;">This link expires in 7 days</p>
      </div>
    </body>
    </html>
  `;
}

function generatePromotionEmailHTML(inviteUrl: string, name?: string): string {
  const safeName = name ? escapeHtml(name) : "";
  const safeUrl = escapeHtml(sanitizeHttpUrl(inviteUrl, `${APP_BASE_URL}/signup?invite=true`));
  return `
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="UTF-8">
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px; }
        .header { text-align: center; padding: 40px 20px; background: linear-gradient(135deg, #10b981 0%, #059669 100%); color: white; border-radius: 16px 16px 0 0; }
        .content { padding: 40px 30px; background: #ffffff; border: 1px solid #e5e7eb; border-top: none; }
        .button { display: inline-block; padding: 16px 40px; background: #10b981; color: white; text-decoration: none; border-radius: 50px; font-weight: 600; font-size: 18px; margin: 20px 0; }
        .footer { text-align: center; padding: 20px; color: #6b7280; font-size: 14px; border-radius: 0 0 16px 16px; background: #f9fafb; border: 1px solid #e5e7eb; border-top: none; }
      </style>
    </head>
    <body>
      <div class="header"><h1>You're Invited!</h1></div>
      <div class="content">
        ${safeName ? `<p>Congrats ${safeName},</p>` : "<p>Congrats,</p>"}
        <p>You've been selected for <strong>early beta access</strong> to The Future You — your personal AI Expert Mentor!</p>
        <p>Click here to create your account and start practicing:</p>
        <div style="text-align: center;"><a href="${safeUrl}" class="button">Get Started</a></div>
        <p>Thanks for helping us build this.</p>
        <p>— The Future You Team</p>
      </div>
      <div class="footer">
        <p style="color: #9ca3af; font-size: 12px;">Questions? Just reply to this email</p>
      </div>
    </body>
    </html>
  `;
}

function generateCompletionEmailHTML(params: {
  name?: string;
  videoTitle?: string;
  videoUrl?: string;
  overallScore?: number | null;
}): string {
  const safeName = params.name ? escapeHtml(params.name) : "";
  const safeTitle = escapeHtml(params.videoTitle || "Your reflection");
  const safeUrl = escapeHtml(sanitizeHttpUrl(params.videoUrl, `${APP_BASE_URL}/dashboard`));
  const hasScore =
    typeof params.overallScore === "number" &&
    Number.isFinite(params.overallScore) &&
    params.overallScore >= 0 &&
    params.overallScore <= 100;
  const scoreSummary = hasScore
    ? `<p style="font-size: 18px; font-weight: 600; color: #0d9488;">Overall score: ${escapeHtml(Math.round(params.overallScore as number))}/100</p>`
    : `<p style="font-size: 16px; font-weight: 600; color: #0d9488;">Your feedback breakdown is ready to view.</p>`;

  return `
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="UTF-8">
      <style>
        body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px; }
        .header { text-align: center; padding: 40px 20px; background: linear-gradient(135deg, #2dd4bf 0%, #0d9488 50%, #0284c7 100%); color: white; border-radius: 16px 16px 0 0; }
        .content { padding: 40px 30px; background: #ffffff; border: 1px solid #e5e7eb; border-top: none; }
        .button { display: inline-block; padding: 14px 36px; background: #0d9488; color: white; text-decoration: none; border-radius: 50px; font-weight: 600; margin: 20px 0; }
        .footer { text-align: center; padding: 20px; color: #6b7280; font-size: 14px; border-radius: 0 0 16px 16px; background: #f9fafb; border: 1px solid #e5e7eb; border-top: none; }
      </style>
    </head>
    <body>
      <div class="header"><h1>Your Reflection Analysis Is Ready</h1></div>
      <div class="content">
        ${safeName ? `<p>Hey ${safeName},</p>` : "<p>Hey there,</p>"}
        <p>We finished analyzing <strong>${safeTitle}</strong>.</p>
        ${scoreSummary}
        <p>Open your dashboard to review the full breakdown, transcript, and next-step coaching notes:</p>
        <div style="text-align: center;"><a href="${safeUrl}" class="button">View Analysis</a></div>
        <p>— The Future You Team</p>
      </div>
      <div class="footer">
        <p style="color: #9ca3af; font-size: 12px;">The Future You — AI Communication Coaching</p>
      </div>
    </body>
    </html>
  `;
}

serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return new Response(
      JSON.stringify({ error: "Method not allowed" }),
      { status: 405, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  }

  try {
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") || "";
    const internalSecret = Deno.env.get("SEND_EMAIL_SECRET") || "";
    const expectedSecret = internalSecret || serviceRoleKey;
    if (!expectedSecret) {
      console.error("Neither SEND_EMAIL_SECRET nor SUPABASE_SERVICE_ROLE_KEY is configured");
      return new Response(
        JSON.stringify({ error: "Email endpoint authentication not configured." }),
        { status: 503, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    const authHeader = req.headers.get("authorization") || "";
    const providedToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!providedToken || providedToken.length !== expectedSecret.length) {
      return new Response(
        JSON.stringify({ error: "Unauthorized" }),
        { status: 401, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }
    let diff = 0;
    for (let i = 0; i < expectedSecret.length; i++) {
      diff |= providedToken.charCodeAt(i) ^ expectedSecret.charCodeAt(i);
    }
    if (diff !== 0) {
      return new Response(
        JSON.stringify({ error: "Unauthorized" }),
        { status: 401, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    if (!RESEND_API_KEY) {
      console.error("RESEND_API_KEY not configured in Supabase secrets");
      return new Response(
        JSON.stringify({ error: "Email service not configured." }),
        { status: 503, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    const { type, to, name, confirmToken, videoTitle, videoUrl, overallScore } = await req.json();

    if (!to || typeof to !== "string") {
      return new Response(
        JSON.stringify({ error: "Recipient email (to) is required" }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    let subject = "";
    let html = "";

    if (type === "confirmation") {
      if (!confirmToken || typeof confirmToken !== "string") {
        return new Response(
          JSON.stringify({ error: "confirmToken is required for confirmation emails" }),
          { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } }
        );
      }
      const confirmUrl = `${APP_BASE_URL}/waitlist/confirm?token=${encodeURIComponent(confirmToken)}`;
      subject = "Confirm your spot on The Future You beta waitlist";
      html = generateConfirmationEmailHTML(confirmUrl, name);
    } else if (type === "promotion") {
      const inviteUrl = `${APP_BASE_URL}/signup?invite=true`;
      subject = "You're invited: Beta Access to The Future You";
      html = generatePromotionEmailHTML(inviteUrl, name);
    } else if (type === "completion") {
      const safeSubjectTitle = typeof videoTitle === "string" && videoTitle.trim()
        ? videoTitle.replace(/[\r\n]+/g, " ").trim().slice(0, 80)
        : "Your reflection";
      subject = `Your analysis is ready: ${safeSubjectTitle}`;
      html = generateCompletionEmailHTML({
        name: typeof name === "string" ? name : undefined,
        videoTitle: safeSubjectTitle,
        videoUrl,
        overallScore: typeof overallScore === "number" ? overallScore : null,
      });
    } else {
      return new Response(
        JSON.stringify({ error: "Invalid email type. Use 'confirmation', 'promotion', or 'completion'." }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    console.log(`Sending ${type} email via Resend...`);

    const response = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Authorization": `Bearer ${RESEND_API_KEY}`,
      },
      body: JSON.stringify({
        from: `${FROM_NAME} <${FROM_EMAIL}>`,
        to: [to],
        subject,
        html,
      }),
    });

    const responseData = await response.json();

    if (!response.ok) {
      console.error("Resend API error:", responseData);
      throw new Error(responseData.message || "Failed to send email via Resend");
    }

    console.log("Email sent successfully:", responseData?.id);

    return new Response(
      JSON.stringify({ success: true, message: "Email sent successfully", id: responseData.id }),
      { status: 200, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  } catch (error) {
    console.error("Email error:", error);
    const message = error instanceof Error ? error.message : "Failed to send email";
    return new Response(
      JSON.stringify({ error: message }),
      { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } }
    );
  }
});
