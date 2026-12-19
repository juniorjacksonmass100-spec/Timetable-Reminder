-- StudySync / Timetable Reminder Supabase Migration v1.38
-- Admin-Assisted Password Reset Requests (Phone-number accounts)
-- Safe to re-run multiple times in Supabase SQL Editor.

CREATE TABLE IF NOT EXISTS public.password_reset_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone_number TEXT NOT NULL CHECK (char_length(trim(phone_number)) BETWEEN 9 AND 20),
    full_name_hint TEXT NOT NULL DEFAULT '',
    university_hint TEXT NOT NULL DEFAULT '',
    note TEXT NOT NULL DEFAULT '' CHECK (char_length(note) <= 500),
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'RESOLVED', 'REJECTED')),
    admin_note TEXT NOT NULL DEFAULT '',
    resolved_by UUID NULL REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at_millis BIGINT NOT NULL DEFAULT (floor(extract(epoch from now()) * 1000)),
    resolved_at_millis BIGINT NULL
);

CREATE INDEX IF NOT EXISTS idx_password_reset_requests_status_created
    ON public.password_reset_requests (status, created_at_millis DESC);

CREATE INDEX IF NOT EXISTS idx_password_reset_requests_phone_status
    ON public.password_reset_requests (phone_number, status, created_at_millis DESC);

ALTER TABLE public.password_reset_requests ENABLE ROW LEVEL SECURITY;

-- Zero-trust: students can never SELECT/UPDATE/DELETE reset requests (protects phone numbers).
DROP POLICY IF EXISTS "Admins can read password reset requests" ON public.password_reset_requests;
CREATE POLICY "Admins can read password reset requests"
    ON public.password_reset_requests
    FOR SELECT
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS "Admins can update password reset requests" ON public.password_reset_requests;
CREATE POLICY "Admins can update password reset requests"
    ON public.password_reset_requests
    FOR UPDATE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

DROP POLICY IF EXISTS "Admins can delete password reset requests" ON public.password_reset_requests;
CREATE POLICY "Admins can delete password reset requests"
    ON public.password_reset_requests
    FOR DELETE
    TO authenticated
    USING (
        EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'
        )
    );

-- Rate-limited, privacy-safe RPC callable by anon/authenticated from the Sign In screen.
-- Deduplicates identical PENDING phone requests within 30 minutes and never leaks whether
-- a phone number is registered.
CREATE OR REPLACE FUNCTION public.submit_password_reset_request(
    p_phone_number TEXT,
    p_full_name_hint TEXT DEFAULT '',
    p_university_hint TEXT DEFAULT '',
    p_note TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_phone TEXT;
    v_now BIGINT;
    v_existing_id UUID;
BEGIN
    v_phone := regexp_replace(coalesce(p_phone_number, ''), '[^0-9+]', '', 'g');
    IF char_length(regexp_replace(v_phone, '[^0-9]', '', 'g')) NOT BETWEEN 9 AND 15 THEN
        RAISE EXCEPTION 'Please enter a valid phone number.';
    END IF;

    v_now := floor(extract(epoch from now()) * 1000)::BIGINT;

    -- Silently deduplicate if this phone already has a recent pending request (30 min window)
    SELECT id INTO v_existing_id
    FROM public.password_reset_requests
    WHERE phone_number = v_phone
      AND status = 'PENDING'
      AND created_at_millis > (v_now - 1800000)
    LIMIT 1;

    IF v_existing_id IS NOT NULL THEN
        RETURN jsonb_build_object('ok', true, 'deduplicated', true);
    END IF;

    INSERT INTO public.password_reset_requests (
        phone_number,
        full_name_hint,
        university_hint,
        note,
        status,
        created_at_millis
    )
    VALUES (
        v_phone,
        left(trim(coalesce(p_full_name_hint, '')), 120),
        left(trim(coalesce(p_university_hint, '')), 60),
        left(trim(coalesce(p_note, '')), 500),
        'PENDING',
        v_now
    );

    RETURN jsonb_build_object('ok', true, 'deduplicated', false);
END;
$$;

REVOKE ALL ON FUNCTION public.submit_password_reset_request(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.submit_password_reset_request(TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;

-- Optional instant admin alerts when app is closed:
-- In Supabase Dashboard -> Database -> Webhooks -> Create webhook:
--   Table: public.password_reset_requests
--   Events: INSERT
--   Type: Supabase Edge Functions
--   Function: notify-admin-reset
-- Configure secrets via: supabase secrets set NTFY_TOPIC=your-private-topic
-- (or TELEGRAM_BOT_TOKEN=... TELEGRAM_CHAT_ID=...).
