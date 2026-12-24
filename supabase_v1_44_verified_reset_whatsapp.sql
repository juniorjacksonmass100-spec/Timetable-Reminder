-- ==============================================================================
-- StudySync / Timetable Reminder Supabase Migration v1.44
-- 1) Adds `whatsapp_number` to `public.password_reset_requests`
-- 2) Updates `submit_password_reset_request` RPC to CHECK whether the phone
--    number is actually registered in `public.profiles` OR `auth.users` before
--    creating a reset request. Returns { ok: false, error: 'NOT_REGISTERED' }
--    when no account matches.
--
-- ALSO remember to deploy the already-written Edge Function once:
--   supabase functions deploy admin-reset-password
-- Safe to re-run multiple times in Supabase SQL Editor.
-- ==============================================================================

ALTER TABLE public.password_reset_requests
    ADD COLUMN IF NOT EXISTS whatsapp_number TEXT NOT NULL DEFAULT '';

DROP FUNCTION IF EXISTS public.submit_password_reset_request(TEXT, TEXT, TEXT, TEXT);

CREATE OR REPLACE FUNCTION public.submit_password_reset_request(
    p_phone_number TEXT,
    p_full_name_hint TEXT DEFAULT '',
    p_university_hint TEXT DEFAULT '',
    p_note TEXT DEFAULT '',
    p_whatsapp_number TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_raw_phone TEXT;
    v_digits TEXT;
    v_tz_digits TEXT;
    v_e164 TEXT;
    v_local_zero TEXT;
    v_alias_candidates TEXT[];
    v_phone_candidates TEXT[];
    v_whatsapp TEXT;
    v_wa_digits TEXT;
    v_now BIGINT;
    v_is_registered BOOLEAN := FALSE;
    v_existing_id UUID;
BEGIN
    v_raw_phone := regexp_replace(coalesce(p_phone_number, ''), '[^0-9+]', '', 'g');
    v_digits := regexp_replace(v_raw_phone, '[^0-9]', '', 'g');

    IF char_length(v_digits) NOT BETWEEN 9 AND 15 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'INVALID_PHONE');
    END IF;

    -- Build normalized TZ & legacy lookup candidates
    IF v_digits LIKE '00255%' THEN
        v_tz_digits := substr(v_digits, 3);
    ELSIF v_digits LIKE '255%' THEN
        v_tz_digits := v_digits;
    ELSIF v_digits LIKE '0%' AND char_length(v_digits) = 10 THEN
        v_tz_digits := '255' || substr(v_digits, 2);
    ELSIF char_length(v_digits) = 9 THEN
        v_tz_digits := '255' || v_digits;
    ELSE
        v_tz_digits := v_digits;
    END IF;

    v_e164 := '+' || v_tz_digits;
    v_local_zero := CASE WHEN v_tz_digits LIKE '255%' THEN '0' || substr(v_tz_digits, 4) ELSE v_digits END;

    v_phone_candidates := ARRAY[
        v_e164,
        v_tz_digits,
        v_local_zero,
        '+' || v_digits,
        v_digits
    ];

    v_alias_candidates := ARRAY[
        'p_' || v_tz_digits || '@phone.studysync.app',
        'p_' || v_digits || '@phone.studysync.app'
    ];

    -- Check public.profiles first, then auth.users synthetic alias email
    SELECT EXISTS (
        SELECT 1
        FROM public.profiles p
        WHERE regexp_replace(coalesce(p.phone_number, ''), '[^0-9+]', '', 'g') = ANY(v_phone_candidates)
    ) INTO v_is_registered;

    IF NOT v_is_registered THEN
        SELECT EXISTS (
            SELECT 1
            FROM auth.users u
            WHERE lower(coalesce(u.email, '')) = ANY(v_alias_candidates)
        ) INTO v_is_registered;
    END IF;

    IF NOT v_is_registered THEN
        RETURN jsonb_build_object('ok', false, 'error', 'NOT_REGISTERED');
    END IF;

    -- Normalize optional active WhatsApp delivery number (defaults to registered number)
    v_whatsapp := regexp_replace(coalesce(p_whatsapp_number, ''), '[^0-9+]', '', 'g');
    v_wa_digits := regexp_replace(v_whatsapp, '[^0-9]', '', 'g');
    IF char_length(v_wa_digits) = 0 THEN
        v_whatsapp := v_e164;
    ELSIF char_length(v_wa_digits) BETWEEN 9 AND 15 THEN
        IF v_wa_digits LIKE '00255%' THEN
            v_whatsapp := '+' || substr(v_wa_digits, 3);
        ELSIF v_wa_digits LIKE '0%' AND char_length(v_wa_digits) = 10 THEN
            v_whatsapp := '+255' || substr(v_wa_digits, 2);
        ELSIF NOT v_whatsapp LIKE '+%' THEN
            v_whatsapp := '+' || v_wa_digits;
        END IF;
    ELSE
        RETURN jsonb_build_object('ok', false, 'error', 'INVALID_WHATSAPP');
    END IF;

    v_now := floor(extract(epoch from now()) * 1000)::BIGINT;

    -- Deduplicate identical PENDING phone requests within 30 minutes
    SELECT id INTO v_existing_id
    FROM public.password_reset_requests
    WHERE phone_number = v_e164
      AND status = 'PENDING'
      AND created_at_millis > (v_now - 1800000)
    LIMIT 1;

    IF v_existing_id IS NOT NULL THEN
        UPDATE public.password_reset_requests
        SET whatsapp_number = v_whatsapp,
            full_name_hint = COALESCE(NULLIF(left(trim(coalesce(p_full_name_hint, '')), 120), ''), full_name_hint),
            university_hint = COALESCE(NULLIF(left(trim(coalesce(p_university_hint, '')), 60), ''), university_hint),
            note = COALESCE(NULLIF(left(trim(coalesce(p_note, '')), 500), ''), note)
        WHERE id = v_existing_id;
        RETURN jsonb_build_object('ok', true, 'deduplicated', true);
    END IF;

    INSERT INTO public.password_reset_requests (
        phone_number,
        whatsapp_number,
        full_name_hint,
        university_hint,
        note,
        status,
        created_at_millis
    )
    VALUES (
        v_e164,
        v_whatsapp,
        left(trim(coalesce(p_full_name_hint, '')), 120),
        left(trim(coalesce(p_university_hint, '')), 60),
        left(trim(coalesce(p_note, '')), 500),
        'PENDING',
        v_now
    );

    RETURN jsonb_build_object('ok', true, 'deduplicated', false);
END;
$$;

REVOKE ALL ON FUNCTION public.submit_password_reset_request(TEXT, TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.submit_password_reset_request(TEXT, TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;
