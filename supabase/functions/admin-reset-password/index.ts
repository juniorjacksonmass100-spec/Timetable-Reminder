// Supabase Edge Function: admin-reset-password
// Deploy with: supabase functions deploy admin-reset-password
//
// Securely resets a phone-registered student's password using the server-side
// SUPABASE_SERVICE_ROLE_KEY (never embedded in the Android app).
// Only callers whose public.profiles.role === 'admin' are allowed.

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const PHONE_ALIAS_DOMAIN = "phone.studysync.app";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function toPhoneAuthEmail(phone: string): string {
  const digits = phone.replace(/[^0-9]/g, "");
  return `p_${digits}@${PHONE_ALIAS_DOMAIN}`;
}

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed." }, 405);
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

    if (!supabaseUrl || !anonKey || !serviceRoleKey) {
      return jsonResponse({ error: "Server configuration missing." }, 500);
    }

    const authHeader = req.headers.get("Authorization") ?? "";
    if (!authHeader.startsWith("Bearer ")) {
      return jsonResponse({ error: "Missing Authorization header." }, 401);
    }

    // Verify caller identity using the caller's JWT
    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
    });
    const {
      data: { user: caller },
      error: callerErr,
    } = await userClient.auth.getUser();

    if (callerErr || !caller) {
      return jsonResponse({ error: "Unauthorized session." }, 401);
    }

    const adminClient = createClient(supabaseUrl, serviceRoleKey, {
      auth: { autoRefreshToken: false, persistSession: false },
    });

    // Strict admin role check from public.profiles
    const { data: callerProfile, error: profErr } = await adminClient
      .from("profiles")
      .select("role")
      .eq("id", caller.id)
      .maybeSingle();

    if (profErr || callerProfile?.role !== "admin") {
      return jsonResponse({ error: "Admin privileges required." }, 403);
    }

    const payload = await req.json();
    const requestId = String(payload?.request_id ?? "").trim();
    const phoneNumber = String(payload?.phone_number ?? "").trim();
    const newPassword = String(payload?.new_password ?? "");
    const adminNote = String(payload?.admin_note ?? "").trim().slice(0, 500);

    const digitsOnly = phoneNumber.replace(/[^0-9]/g, "");
    if (digitsOnly.length < 9 || digitsOnly.length > 15) {
      return jsonResponse({ error: "Valid phone_number is required." }, 400);
    }
    if (newPassword.length < 6 || newPassword.length > 128) {
      return jsonResponse({ error: "Password must be 6 to 128 characters." }, 400);
    }

    const targetEmail = toPhoneAuthEmail(phoneNumber);
    let targetUserId: string | null = null;

    // 1. Fast lookup via public.profiles.phone_number
    const normalizedCandidates = [
      phoneNumber,
      `+${digitsOnly}`,
      digitsOnly,
    ];
    const { data: matchedProfile } = await adminClient
      .from("profiles")
      .select("id")
      .in("phone_number", normalizedCandidates)
      .limit(1)
      .maybeSingle();

    if (matchedProfile?.id) {
      targetUserId = matchedProfile.id;
    }

    // 2. Fallback: paginate auth.users looking for synthetic phone alias email
    if (!targetUserId) {
      let page = 1;
      const perPage = 200;
      while (!targetUserId && page <= 50) {
        const { data: listData, error: listErr } = await adminClient.auth.admin.listUsers({
          page,
          perPage,
        });
        if (listErr) break;
        const users = listData?.users ?? [];
        const match = users.find(
          (u) => (u.email ?? "").toLowerCase() === targetEmail.toLowerCase(),
        );
        if (match) {
          targetUserId = match.id;
          break;
        }
        if (users.length < perPage) break;
        page += 1;
      }
    }

    if (!targetUserId) {
      return jsonResponse(
        { error: "No account found matching that phone number." },
        404,
      );
    }

    const { error: updateErr } = await adminClient.auth.admin.updateUserById(
      targetUserId,
      { password: newPassword },
    );
    if (updateErr) {
      return jsonResponse({ error: updateErr.message || "Failed to update password." }, 500);
    }

    if (requestId) {
      await adminClient
        .from("password_reset_requests")
        .update({
          status: "RESOLVED",
          resolved_by: caller.id,
          resolved_at_millis: Date.now(),
          admin_note: adminNote || "Temporary password set by admin.",
        })
        .eq("id", requestId);
    }

    return jsonResponse({ ok: true, user_id: targetUserId });
  } catch (err) {
    return jsonResponse(
      { error: err instanceof Error ? err.message : "Unexpected server error." },
      500,
    );
  }
});
