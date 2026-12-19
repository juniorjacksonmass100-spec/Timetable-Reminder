// Supabase Edge Function: notify-admin-reset
// Deploy with: supabase functions deploy notify-admin-reset --no-verify-jwt
// Wire up as a Supabase Database Webhook on INSERT -> public.password_reset_requests
//
// Sends a FREE instant push notification to the admin's phone even when the app is closed!
// Configure ONE or BOTH secrets in Supabase Dashboard -> Edge Functions -> Secrets:
//   Option A (ntfy.sh - zero signup, free app on Play Store):
//     NTFY_TOPIC = your_long_random_secret_topic
//   Option B (Telegram Bot - 100% free, instant push):
//     TELEGRAM_BOT_TOKEN = 123456:ABC...
//     TELEGRAM_CHAT_ID = 987654321
//   Optional webhook secret verification header:
//     RESET_WEBHOOK_SECRET = your_shared_secret

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }

  const expectedSecret = Deno.env.get("RESET_WEBHOOK_SECRET") ?? "";
  if (expectedSecret) {
    const provided = req.headers.get("x-webhook-secret") ?? "";
    if (provided !== expectedSecret) {
      return new Response("Forbidden", { status: 403 });
    }
  }

  try {
    const body = await req.json();
    const record = body?.record ?? body ?? {};
    const phone = String(record.phone_number ?? "Unknown phone");
    const name = String(record.full_name_hint ?? "").trim();
    const uni = String(record.university_hint ?? "").trim();
    const note = String(record.note ?? "").trim();

    const title = "Password Reset Request";
    const lines = [
      name ? `Student: ${name}` : null,
      `Phone: ${phone}`,
      uni ? `University: ${uni}` : null,
      note ? `Note: ${note}` : null,
      "Open Admin Console -> Resets to verify & set a temporary password.",
    ].filter(Boolean);
    const message = lines.join("\n");

    const results: string[] = [];

    // Option A: ntfy.sh (free push notification to Android/iOS)
    const ntfyTopic = (Deno.env.get("NTFY_TOPIC") ?? "").trim();
    if (ntfyTopic) {
      const resp = await fetch(`https://ntfy.sh/${encodeURIComponent(ntfyTopic)}`, {
        method: "POST",
        headers: {
          "Title": title,
          "Priority": "high",
          "Tags": "lock,bell",
        },
        body: message,
      });
      results.push(`ntfy:${resp.status}`);
    }

    // Option B: Telegram Bot (100% free)
    const tgToken = (Deno.env.get("TELEGRAM_BOT_TOKEN") ?? "").trim();
    const tgChatId = (Deno.env.get("TELEGRAM_CHAT_ID") ?? "").trim();
    if (tgToken && tgChatId) {
      const resp = await fetch(`https://api.telegram.org/bot${tgToken}/sendMessage`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          chat_id: tgChatId,
          text: `🔐 ${title}\n\n${message}`,
        }),
      });
      results.push(`telegram:${resp.status}`);
    }

    return new Response(JSON.stringify({ ok: true, delivered: results }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({ ok: false, error: err instanceof Error ? err.message : "Error" }),
      { status: 500, headers: { "Content-Type": "application/json" } },
    );
  }
});
