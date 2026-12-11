// Deprecated Supabase Edge Function: process-recordings
// Retired in favor of backend/local-processor polling `recordings` with status='uploaded'
// and worker leases, replacing the legacy `pending` / `localhost:3001/analyze` contract.

import { serve } from "https://deno.land/std@0.168.0/http/server.ts";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  return new Response(
    JSON.stringify({
      error: "Deprecated endpoint",
      message:
        "process-recordings has been retired. Recordings are queued via record-complete (status='uploaded') and processed by backend/local-processor.",
    }),
    {
      status: 410,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    }
  );
});
