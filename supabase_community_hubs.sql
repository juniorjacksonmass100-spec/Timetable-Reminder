-- ==============================================================================
-- Campus Community Hubs (Configurable WhatsApp & Telegram Invite Links)
-- Run in Supabase SQL Editor. Public read-only; admins manage links via Studio
-- or service role so compromised invite URLs can be rotated without app updates.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS public.community_hubs (
    university_key TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,
    whatsapp_url TEXT,
    telegram_url TEXT,
    channel_note TEXT NOT NULL DEFAULT '',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at_millis BIGINT NOT NULL DEFAULT (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT
);

ALTER TABLE public.community_hubs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "community_hubs_public_read" ON public.community_hubs;
CREATE POLICY "community_hubs_public_read"
    ON public.community_hubs
    FOR SELECT
    TO anon, authenticated
    USING (is_active = TRUE);

-- NOTE: Leave URLs NULL until you paste your real WhatsApp/Telegram invite links!
-- Example update once you create a channel/group:
-- INSERT INTO public.community_hubs (university_key, display_name, whatsapp_url, telegram_url, channel_note)
-- VALUES (
--   'IFM',
--   'IFM Student Hub',
--   'https://whatsapp.com/channel/YOUR_REAL_CHANNEL_ID',
--   'https://t.me/YOUR_REAL_GROUP_HANDLE',
--   'Timetable alerts, study sprints & peer Q&A'
-- )
-- ON CONFLICT (university_key) DO UPDATE SET
--   whatsapp_url = EXCLUDED.whatsapp_url,
--   telegram_url = EXCLUDED.telegram_url,
--   channel_note = EXCLUDED.channel_note,
--   is_active = TRUE,
--   updated_at_millis = (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT;
