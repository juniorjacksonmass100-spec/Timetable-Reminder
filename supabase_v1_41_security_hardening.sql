-- =============================================================================
-- Timetable Reminder — Server-Side Security & Role Escalation Protection
-- Migration: supabase_v1_41_security_hardening.sql
-- Safe to run multiple times (idempotent).
--
-- Prevents any authenticated student from promoting themselves (or changing
-- account role) to 'admin' via direct REST calls against public.profiles.
-- =============================================================================

BEGIN;

-- 1. Enforce immutable profile.role from client REST requests
CREATE OR REPLACE FUNCTION public.protect_profile_role()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_jwt_role TEXT := COALESCE(current_setting('request.jwt.claim.role', TRUE), '');
    v_db_user TEXT := COALESCE(session_user, '');
BEGIN
    -- Only allow role assignment from trusted service_role or SQL Editor admin sessions
    IF v_jwt_role = 'service_role' OR v_db_user IN ('postgres', 'supabase_admin') THEN
        NEW.role := COALESCE(NULLIF(TRIM(NEW.role), ''), 'student');
        RETURN NEW;
    END IF;

    IF TG_OP = 'INSERT' THEN
        NEW.role := 'student';
        RETURN NEW;
    END IF;

    -- On UPDATE, keep the existing server role immutable for regular clients
    NEW.role := OLD.role;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_protect_profile_role ON public.profiles;
CREATE TRIGGER trg_protect_profile_role
    BEFORE INSERT OR UPDATE ON public.profiles
    FOR EACH ROW
    EXECUTE FUNCTION public.protect_profile_role();

-- 2. Tighten public.profiles RLS WITH CHECK on updates
DROP POLICY IF EXISTS "Users can update own profile" ON public.profiles;
CREATE POLICY "Users can update own profile"
    ON public.profiles
    FOR UPDATE
    USING (auth.uid() = id)
    WITH CHECK (auth.uid() = id);

COMMIT;
