-- ============================================================================
-- SOREVIA ANDROID MUSIC APPLICATION — SUPABASE POSTGRESQL SCHEMA & RLS
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. PROFILES
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT,
    full_name TEXT,
    avatar_url TEXT,
    streaming_quality TEXT NOT NULL DEFAULT 'high' CHECK (streaming_quality IN ('normal', 'high', 'lossless')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. ARTISTS
CREATE TABLE IF NOT EXISTS public.artists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    bio TEXT DEFAULT '',
    genre TEXT DEFAULT '',
    avatar_url TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. ALBUMS
CREATE TABLE IF NOT EXISTS public.albums (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    artist_id UUID REFERENCES public.artists(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    cover_url TEXT DEFAULT '',
    release_year INT,
    genre TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. SONGS
CREATE TABLE IF NOT EXISTS public.songs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    artist_id UUID REFERENCES public.artists(id) ON DELETE SET NULL,
    album_id UUID REFERENCES public.albums(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    artist_name TEXT NOT NULL,
    album_title TEXT DEFAULT '',
    genre TEXT DEFAULT 'Electronic',
    mood TEXT DEFAULT 'Chill',
    category TEXT DEFAULT 'Recommended',
    cover_url TEXT DEFAULT '',
    audio_url TEXT NOT NULL,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. PLAYLISTS
CREATE TABLE IF NOT EXISTS public.playlists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT DEFAULT '',
    cover_url TEXT DEFAULT '',
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6. PLAYLIST_SONGS
CREATE TABLE IF NOT EXISTS public.playlist_songs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    playlist_id UUID NOT NULL REFERENCES public.playlists(id) ON DELETE CASCADE,
    song_id UUID NOT NULL REFERENCES public.songs(id) ON DELETE CASCADE,
    position INT NOT NULL DEFAULT 0,
    added_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (playlist_id, song_id)
);

-- 7. FAVORITES
CREATE TABLE IF NOT EXISTS public.favorites (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id UUID NOT NULL REFERENCES public.songs(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, song_id)
);

-- 8. LISTENING_HISTORY
CREATE TABLE IF NOT EXISTS public.listening_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id UUID NOT NULL REFERENCES public.songs(id) ON DELETE CASCADE,
    played_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================================
-- INDEXES
-- ============================================================================
CREATE INDEX IF NOT EXISTS idx_albums_artist_id ON public.albums(artist_id);
CREATE INDEX IF NOT EXISTS idx_songs_artist_id ON public.songs(artist_id);
CREATE INDEX IF NOT EXISTS idx_songs_album_id ON public.songs(album_id);
CREATE INDEX IF NOT EXISTS idx_songs_genre ON public.songs(genre);
CREATE INDEX IF NOT EXISTS idx_songs_category ON public.songs(category);
CREATE INDEX IF NOT EXISTS idx_playlists_user_id ON public.playlists(user_id);
CREATE INDEX IF NOT EXISTS idx_playlist_songs_playlist_id ON public.playlist_songs(playlist_id);
CREATE INDEX IF NOT EXISTS idx_favorites_user_id ON public.favorites(user_id);
CREATE INDEX IF NOT EXISTS idx_listening_history_user_played ON public.listening_history(user_id, played_at DESC);

-- ============================================================================
-- TRIGGERS: updated_at & auto profile creation
-- ============================================================================
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_profiles_updated_at ON public.profiles;
CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

DROP TRIGGER IF EXISTS trg_playlists_updated_at ON public.playlists;
CREATE TRIGGER trg_playlists_updated_at
    BEFORE UPDATE ON public.playlists
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO public.profiles (id, email, full_name, avatar_url)
    VALUES (
        NEW.id,
        NEW.email,
        COALESCE(NEW.raw_user_meta_data->>'full_name', NEW.raw_user_meta_data->>'name', split_part(NEW.email, '@', 1)),
        COALESCE(NEW.raw_user_meta_data->>'avatar_url', NEW.raw_user_meta_data->>'picture', '')
    )
    ON CONFLICT (id) DO NOTHING;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- ============================================================================
-- ROW LEVEL SECURITY (RLS)
-- ============================================================================
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.albums ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.playlists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.playlist_songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listening_history ENABLE ROW LEVEL SECURITY;

-- Profiles: users can view and update only their own profile
CREATE POLICY "Users can view own profile" ON public.profiles
    FOR SELECT USING (auth.uid() = id);
CREATE POLICY "Users can insert own profile" ON public.profiles
    FOR INSERT WITH CHECK (auth.uid() = id);
CREATE POLICY "Users can update own profile" ON public.profiles
    FOR UPDATE USING (auth.uid() = id) WITH CHECK (auth.uid() = id);

-- Public read-only catalog: artists, albums, public songs
CREATE POLICY "Public read artists" ON public.artists
    FOR SELECT USING (true);
CREATE POLICY "Public read albums" ON public.albums
    FOR SELECT USING (true);
CREATE POLICY "Public read songs" ON public.songs
    FOR SELECT USING (is_public = true);

-- Playlists: owner full CRUD, public read if is_public = true
CREATE POLICY "Read own or public playlists" ON public.playlists
    FOR SELECT USING (auth.uid() = user_id OR is_public = true);
CREATE POLICY "Insert own playlists" ON public.playlists
    FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Update own playlists" ON public.playlists
    FOR UPDATE USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Delete own playlists" ON public.playlists
    FOR DELETE USING (auth.uid() = user_id);

-- Playlist songs: controlled via parent playlist ownership
CREATE POLICY "Read playlist songs" ON public.playlist_songs
    FOR SELECT USING (
        EXISTS (
            SELECT 1 FROM public.playlists p
            WHERE p.id = playlist_id AND (p.user_id = auth.uid() OR p.is_public = true)
        )
    );
CREATE POLICY "Modify own playlist songs" ON public.playlist_songs
    FOR INSERT WITH CHECK (
        EXISTS (
            SELECT 1 FROM public.playlists p
            WHERE p.id = playlist_id AND p.user_id = auth.uid()
        )
    );
CREATE POLICY "Delete own playlist songs" ON public.playlist_songs
    FOR DELETE USING (
        EXISTS (
            SELECT 1 FROM public.playlists p
            WHERE p.id = playlist_id AND p.user_id = auth.uid()
        )
    );

-- Favorites: strict user_id ownership
CREATE POLICY "Read own favorites" ON public.favorites
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Insert own favorites" ON public.favorites
    FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Delete own favorites" ON public.favorites
    FOR DELETE USING (auth.uid() = user_id);

-- Listening history: strict user_id ownership
CREATE POLICY "Read own listening history" ON public.listening_history
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Insert own listening history" ON public.listening_history
    FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Delete own listening history" ON public.listening_history
    FOR DELETE USING (auth.uid() = user_id);

-- 9. USER_STREAKS (PHASE 6 LISTENING & LOGIN STREAK)
CREATE TABLE IF NOT EXISTS public.user_streaks (
    user_id UUID PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    current_streak INT NOT NULL DEFAULT 0 CHECK (current_streak >= 0),
    longest_streak INT NOT NULL DEFAULT 0 CHECK (longest_streak >= 0),
    last_login_date DATE,
    recent_activity_dates JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_streaks_last_login ON public.user_streaks(last_login_date DESC);

DROP TRIGGER IF EXISTS trg_user_streaks_updated_at ON public.user_streaks;
CREATE TRIGGER trg_user_streaks_updated_at
    BEFORE UPDATE ON public.user_streaks
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

ALTER TABLE public.user_streaks ENABLE ROW LEVEL SECURITY;

-- Users may read only their own streak; mutations go exclusively through record_daily_login_streak()
CREATE POLICY "Read own user streak" ON public.user_streaks
    FOR SELECT USING (auth.uid() = user_id);

CREATE OR REPLACE FUNCTION public.record_daily_login_streak(p_local_date DATE DEFAULT CURRENT_DATE)
RETURNS TABLE (
    user_id UUID,
    current_streak INT,
    longest_streak INT,
    last_login_date DATE,
    recent_activity_dates JSONB,
    logged_in_today BOOLEAN,
    streak_reset BOOLEAN
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_row public.user_streaks%ROWTYPE;
    v_new_streak INT;
    v_new_longest INT;
    v_was_reset BOOLEAN := FALSE;
    v_dates JSONB;
    v_date_str TEXT;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Unauthorized: user must be signed in';
    END IF;

    -- Prevent client clock manipulation beyond global timezone bounds (-12h .. +14h)
    IF p_local_date IS NULL OR ABS(p_local_date - CURRENT_DATE) > 1 THEN
        p_local_date := CURRENT_DATE;
    END IF;

    v_date_str := to_char(p_local_date, 'YYYY-MM-DD');

    -- Ensure profile row exists if auth trigger raced
    INSERT INTO public.profiles (id)
    VALUES (v_uid)
    ON CONFLICT (id) DO NOTHING;

    -- Create initial streak row atomically if absent
    INSERT INTO public.user_streaks (user_id, current_streak, longest_streak, last_login_date, recent_activity_dates)
    VALUES (v_uid, 0, 0, NULL, '[]'::jsonb)
    ON CONFLICT (user_id) DO NOTHING;

    -- Lock row to prevent concurrent increment races
    SELECT * INTO v_row
    FROM public.user_streaks us
    WHERE us.user_id = v_uid
    FOR UPDATE;

    IF v_row.last_login_date IS NULL THEN
        -- First login ever -> starts at 1
        v_new_streak := 1;
    ELSIF v_row.last_login_date = p_local_date THEN
        -- Already logged in on this local calendar day -> no double increment
        v_new_streak := GREATEST(v_row.current_streak, 1);
    ELSIF v_row.last_login_date = (p_local_date - INTERVAL '1 day')::DATE THEN
        -- Consecutive day -> increment by 1
        v_new_streak := v_row.current_streak + 1;
    ELSIF v_row.last_login_date > p_local_date THEN
        -- Same/slightly behind timezone shift -> do not decrement or double count
        v_new_streak := GREATEST(v_row.current_streak, 1);
    ELSE
        -- Missed at least 1 full calendar day -> streak broken, restarts at 1 on today's login
        v_new_streak := 1;
        IF v_row.current_streak > 0 THEN
            v_was_reset := TRUE;
        END IF;
    END IF;

    v_new_longest := GREATEST(v_row.longest_streak, v_new_streak);

    SELECT COALESCE(jsonb_agg(d ORDER BY d), '[]'::jsonb)
    INTO v_dates
    FROM (
        SELECT DISTINCT elem AS d
        FROM (
            SELECT jsonb_array_elements_text(COALESCE(v_row.recent_activity_dates, '[]'::jsonb)) AS elem
            UNION ALL
            SELECT v_date_str AS elem
        ) merged
        WHERE elem::DATE >= (p_local_date - INTERVAL '13 days')::DATE
    ) filtered;

    UPDATE public.user_streaks us
    SET
        current_streak = v_new_streak,
        longest_streak = v_new_longest,
        last_login_date = GREATEST(COALESCE(v_row.last_login_date, p_local_date), p_local_date),
        recent_activity_dates = v_dates
    WHERE us.user_id = v_uid;

    RETURN QUERY
    SELECT
        v_uid,
        v_new_streak,
        v_new_longest,
        GREATEST(COALESCE(v_row.last_login_date, p_local_date), p_local_date),
        v_dates,
        TRUE,
        v_was_reset;
END;
$$;

REVOKE ALL ON FUNCTION public.record_daily_login_streak(DATE) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.record_daily_login_streak(DATE) TO authenticated;

-- 10. SEARCH_HISTORY (PHASE 7 CROSS-DEVICE SEARCH HISTORY)
CREATE TABLE IF NOT EXISTS public.search_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    query TEXT NOT NULL CHECK (char_length(btrim(query)) BETWEEN 2 AND 80),
    normalized_query TEXT NOT NULL CHECK (char_length(btrim(normalized_query)) BETWEEN 2 AND 80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, normalized_query)
);

CREATE INDEX IF NOT EXISTS idx_search_history_user_updated
    ON public.search_history(user_id, updated_at DESC);

DROP TRIGGER IF EXISTS trg_search_history_updated_at ON public.search_history;
CREATE TRIGGER trg_search_history_updated_at
    BEFORE UPDATE ON public.search_history
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

ALTER TABLE public.search_history ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Read own search history" ON public.search_history
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Insert own search history" ON public.search_history
    FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Update own search history" ON public.search_history
    FOR UPDATE USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Delete own search history" ON public.search_history
    FOR DELETE USING (auth.uid() = user_id);

-- 11. PLAYLIST_SONGS UPDATE POLICY (PHASE 8 TRACK POSITION REORDERING)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE schemaname = 'public'
          AND tablename = 'playlist_songs'
          AND policyname = 'Update own playlist songs'
    ) THEN
        CREATE POLICY "Update own playlist songs" ON public.playlist_songs
            FOR UPDATE USING (
                EXISTS (
                    SELECT 1 FROM public.playlists p
                    WHERE p.id = playlist_id AND p.user_id = auth.uid()
                )
            )
            WITH CHECK (
                EXISTS (
                    SELECT 1 FROM public.playlists p
                    WHERE p.id = playlist_id AND p.user_id = auth.uid()
                )
            );
    END IF;
END $$;

-- 12. USER_TRACK_STATS (PHASE 8 TERATAS SAYA 50 PLAY COUNTS)
CREATE TABLE IF NOT EXISTS public.user_track_stats (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    title TEXT NOT NULL DEFAULT '',
    artist_name TEXT NOT NULL DEFAULT '',
    album_title TEXT NOT NULL DEFAULT '',
    cover_url TEXT DEFAULT '',
    audio_url TEXT DEFAULT '',
    duration_ms BIGINT NOT NULL DEFAULT 0,
    play_count INT NOT NULL DEFAULT 1 CHECK (play_count >= 1),
    last_played_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, song_id)
);

CREATE INDEX IF NOT EXISTS idx_user_track_stats_top50
    ON public.user_track_stats(user_id, play_count DESC, last_played_at DESC);

DROP TRIGGER IF EXISTS trg_user_track_stats_updated_at ON public.user_track_stats;
CREATE TRIGGER trg_user_track_stats_updated_at
    BEFORE UPDATE ON public.user_track_stats
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

ALTER TABLE public.user_track_stats ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Read own track stats" ON public.user_track_stats
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Insert own track stats" ON public.user_track_stats
    FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Update own track stats" ON public.user_track_stats
    FOR UPDATE USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Delete own track stats" ON public.user_track_stats
    FOR DELETE USING (auth.uid() = user_id);

-- ============================================================================
-- 13. PHASE 9 — DENGAR BERSAMA (LISTENING ROOMS, MEMBERS, QUEUE, LIVE CHAT)
-- ============================================================================

-- 13A. LISTENING_ROOMS
CREATE TABLE IF NOT EXISTS public.listening_rooms (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_code TEXT NOT NULL CHECK (room_code ~ '^[A-Z0-9]{6}$'),
    room_name TEXT NOT NULL CHECK (char_length(btrim(room_name)) BETWEEN 1 AND 80),
    host_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'closed', 'expired')),
    current_track_id TEXT,
    current_track_metadata JSONB,
    playback_status TEXT NOT NULL DEFAULT 'paused' CHECK (playback_status IN ('playing', 'paused', 'buffering', 'stopped')),
    playback_position BIGINT NOT NULL DEFAULT 0 CHECK (playback_position >= 0),
    playback_started_at TIMESTAMPTZ,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    closed_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (NOW() + INTERVAL '24 hours'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Strict atomic uniqueness ONLY for active room codes; closed/expired codes become reusable
CREATE UNIQUE INDEX IF NOT EXISTS idx_listening_rooms_active_code
    ON public.listening_rooms(room_code)
    WHERE status = 'active';

CREATE INDEX IF NOT EXISTS idx_listening_rooms_host_status
    ON public.listening_rooms(host_id, status);

CREATE INDEX IF NOT EXISTS idx_listening_rooms_expires_at
    ON public.listening_rooms(expires_at)
    WHERE status = 'active';

DROP TRIGGER IF EXISTS trg_listening_rooms_updated_at ON public.listening_rooms;
CREATE TRIGGER trg_listening_rooms_updated_at
    BEFORE UPDATE ON public.listening_rooms
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- 13B. ROOM_MEMBERS
CREATE TABLE IF NOT EXISTS public.room_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_id UUID NOT NULL REFERENCES public.listening_rooms(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    display_name TEXT NOT NULL DEFAULT '',
    avatar_url TEXT NOT NULL DEFAULT '',
    role TEXT NOT NULL DEFAULT 'listener' CHECK (role IN ('host', 'listener')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    is_online BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (room_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_room_members_room_joined
    ON public.room_members(room_id, joined_at ASC);

-- 13C. ROOM_QUEUE
CREATE TABLE IF NOT EXISTS public.room_queue (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_id UUID NOT NULL REFERENCES public.listening_rooms(id) ON DELETE CASCADE,
    track_id TEXT NOT NULL CHECK (char_length(btrim(track_id)) >= 1),
    track_metadata JSONB NOT NULL,
    position INT NOT NULL DEFAULT 0 CHECK (position >= 0),
    added_by UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_room_queue_room_pos
    ON public.room_queue(room_id, position ASC, created_at ASC);

-- 13D. ROOM_MESSAGES (LIVE CHAT REALTIME)
CREATE TABLE IF NOT EXISTS public.room_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_id UUID NOT NULL REFERENCES public.listening_rooms(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    sender_name TEXT NOT NULL DEFAULT '',
    sender_avatar TEXT NOT NULL DEFAULT '',
    sender_role TEXT NOT NULL DEFAULT 'listener' CHECK (sender_role IN ('host', 'listener')),
    message TEXT NOT NULL CHECK (char_length(btrim(message)) BETWEEN 1 AND 500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_room_messages_room_created
    ON public.room_messages(room_id, created_at DESC, id DESC);

-- 13E. ROOM_ACTION_LIMITS (SERVER-SIDE ANTI-SPAM & JOIN ATTEMPT THROTTLING)
CREATE TABLE IF NOT EXISTS public.room_action_limits (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    action_type TEXT NOT NULL CHECK (action_type IN ('join_attempt', 'chat_send')),
    window_started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    attempt_count INT NOT NULL DEFAULT 0,
    last_action_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    blocked_until TIMESTAMPTZ,
    PRIMARY KEY (user_id, action_type)
);

-- Enable RLS on all Phase 9 tables
ALTER TABLE public.listening_rooms ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.room_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.room_queue ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.room_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.room_action_limits ENABLE ROW LEVEL SECURITY;

-- Replica identity FULL for reliable Realtime DELETE payloads
ALTER TABLE public.listening_rooms REPLICA IDENTITY FULL;
ALTER TABLE public.room_members REPLICA IDENTITY FULL;
ALTER TABLE public.room_queue REPLICA IDENTITY FULL;
ALTER TABLE public.room_messages REPLICA IDENTITY FULL;

-- Helper predicates (SECURITY DEFINER avoids recursive RLS evaluation)
CREATE OR REPLACE FUNCTION public.is_room_member(p_room_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.room_members rm
        WHERE rm.room_id = p_room_id
          AND rm.user_id = auth.uid()
    );
$$;

CREATE OR REPLACE FUNCTION public.is_room_host(p_room_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.listening_rooms lr
        WHERE lr.id = p_room_id
          AND lr.host_id = auth.uid()
    );
$$;

REVOKE ALL ON FUNCTION public.is_room_member(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_room_member(UUID) TO authenticated;
REVOKE ALL ON FUNCTION public.is_room_host(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_room_host(UUID) TO authenticated;

-- Strict Private Room RLS: ONLY current room members can SELECT rows.
-- Non-members cannot discover, list, or read any room, member, queue, or chat message.
-- All mutations run exclusively through validated SECURITY DEFINER RPCs below.
DROP POLICY IF EXISTS "Members can read joined rooms" ON public.listening_rooms;
CREATE POLICY "Members can read joined rooms" ON public.listening_rooms
    FOR SELECT USING (public.is_room_member(id));

DROP POLICY IF EXISTS "Members can read room members" ON public.room_members;
CREATE POLICY "Members can read room members" ON public.room_members
    FOR SELECT USING (public.is_room_member(room_id));

DROP POLICY IF EXISTS "Members can read room queue" ON public.room_queue;
CREATE POLICY "Members can read room queue" ON public.room_queue
    FOR SELECT USING (public.is_room_member(room_id));

DROP POLICY IF EXISTS "Members can read room messages" ON public.room_messages;
CREATE POLICY "Members can read room messages" ON public.room_messages
    FOR SELECT USING (public.is_room_member(room_id));

-- Helper: sync caller profile row safely
CREATE OR REPLACE FUNCTION public.ensure_caller_profile()
RETURNS public.profiles
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_prof public.profiles%ROWTYPE;
    v_email TEXT;
    v_name TEXT;
    v_avatar TEXT;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT
        u.email,
        COALESCE(NULLIF(btrim(u.raw_user_meta_data->>'full_name'), ''), NULLIF(btrim(u.raw_user_meta_data->>'name'), ''), NULLIF(split_part(u.email, '@', 1), ''), 'Pendengar Sorevia'),
        COALESCE(u.raw_user_meta_data->>'avatar_url', u.raw_user_meta_data->>'picture', '')
    INTO v_email, v_name, v_avatar
    FROM auth.users u
    WHERE u.id = v_uid;

    INSERT INTO public.profiles (id, email, full_name, avatar_url)
    VALUES (v_uid, v_email, COALESCE(v_name, 'Pendengar Sorevia'), COALESCE(v_avatar, ''))
    ON CONFLICT (id) DO UPDATE
    SET
        email = COALESCE(NULLIF(public.profiles.email, ''), EXCLUDED.email),
        full_name = COALESCE(NULLIF(btrim(public.profiles.full_name), ''), EXCLUDED.full_name),
        avatar_url = COALESCE(NULLIF(public.profiles.avatar_url, ''), EXCLUDED.avatar_url);

    SELECT * INTO v_prof FROM public.profiles WHERE id = v_uid;
    RETURN v_prof;
END;
$$;

REVOKE ALL ON FUNCTION public.ensure_caller_profile() FROM PUBLIC;

-- Helper: cryptographically random 6-char uppercase A-Z0-9 code
CREATE OR REPLACE FUNCTION public.generate_random_room_code()
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_alphabet CONSTANT TEXT := 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
    v_bytes BYTEA := gen_random_bytes(6);
    v_code TEXT := '';
    v_i INT;
    v_idx INT;
BEGIN
    FOR v_i IN 0..5 LOOP
        v_idx := (get_byte(v_bytes, v_i) % 36) + 1;
        v_code := v_code || substr(v_alphabet, v_idx, 1);
    END LOOP;
    RETURN v_code;
END;
$$;

REVOKE ALL ON FUNCTION public.generate_random_room_code() FROM PUBLIC;

-- 13F. RPC: CREATE_LISTENING_ROOM
CREATE OR REPLACE FUNCTION public.create_listening_room(
    p_room_name TEXT,
    p_current_track_id TEXT DEFAULT NULL,
    p_current_track_metadata JSONB DEFAULT NULL,
    p_playback_position BIGINT DEFAULT 0
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
    v_prof public.profiles%ROWTYPE;
    v_clean_name TEXT;
    v_code TEXT;
    v_room public.listening_rooms%ROWTYPE;
    v_member public.room_members%ROWTYPE;
    v_attempt INT;
    v_now TIMESTAMPTZ := NOW();
BEGIN
    v_prof := public.ensure_caller_profile();
    v_clean_name := btrim(COALESCE(p_room_name, ''));
    IF char_length(v_clean_name) < 1 OR char_length(v_clean_name) > 80 THEN
        RAISE EXCEPTION 'INVALID_ROOM_NAME: Nama room harus 1 hingga 80 karakter.';
    END IF;

    -- Mark any stale active rooms owned by expired timestamp cleanly
    UPDATE public.listening_rooms
    SET status = 'expired', closed_at = COALESCE(closed_at, expires_at), playback_status = 'stopped'
    WHERE status = 'active' AND expires_at <= v_now;

    FOR v_attempt IN 1..16 LOOP
        v_code := public.generate_random_room_code();
        BEGIN
            INSERT INTO public.listening_rooms (
                room_code,
                room_name,
                host_id,
                status,
                current_track_id,
                current_track_metadata,
                playback_status,
                playback_position,
                playback_started_at,
                started_at,
                expires_at
            )
            VALUES (
                v_code,
                v_clean_name,
                v_prof.id,
                'active',
                NULLIF(btrim(COALESCE(p_current_track_id, '')), ''),
                p_current_track_metadata,
                'paused',
                GREATEST(COALESCE(p_playback_position, 0), 0),
                NULL,
                v_now,
                v_now + INTERVAL '24 hours'
            )
            RETURNING * INTO v_room;

            EXIT;
        EXCEPTION
            WHEN unique_violation THEN
                IF v_attempt = 16 THEN
                    RAISE EXCEPTION 'CODE_GENERATION_FAILED: Gagal membuat kode room unik. Coba lagi.';
                END IF;
        END;
    END LOOP;

    INSERT INTO public.room_members (room_id, user_id, display_name, avatar_url, role, joined_at, last_seen_at, is_online)
    VALUES (
        v_room.id,
        v_prof.id,
        COALESCE(NULLIF(btrim(v_prof.full_name), ''), 'Host Sorevia'),
        COALESCE(v_prof.avatar_url, ''),
        'host',
        v_now,
        v_now,
        TRUE
    )
    RETURNING * INTO v_member;

    IF v_room.current_track_id IS NOT NULL AND v_room.current_track_metadata IS NOT NULL THEN
        INSERT INTO public.room_queue (room_id, track_id, track_metadata, position, added_by)
        VALUES (v_room.id, v_room.current_track_id, v_room.current_track_metadata, 0, v_prof.id);
    END IF;

    RETURN jsonb_build_object(
        'room', to_jsonb(v_room),
        'member', to_jsonb(v_member),
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.create_listening_room(TEXT, TEXT, JSONB, BIGINT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_listening_room(TEXT, TEXT, JSONB, BIGINT) TO authenticated;

-- 13G. RPC: JOIN_LISTENING_ROOM (Atomic + Rate Limit + Privacy Safe Errors)
CREATE OR REPLACE FUNCTION public.join_listening_room(p_room_code TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_prof public.profiles%ROWTYPE;
    v_code TEXT;
    v_now TIMESTAMPTZ := NOW();
    v_limit public.room_action_limits%ROWTYPE;
    v_room public.listening_rooms%ROWTYPE;
    v_member public.room_members%ROWTYPE;
    v_role TEXT;
BEGIN
    v_prof := public.ensure_caller_profile();
    v_code := upper(btrim(COALESCE(p_room_code, '')));

    IF v_code !~ '^[A-Z0-9]{6}$' THEN
        RAISE EXCEPTION 'INVALID_CODE_FORMAT: Kode room harus 6 karakter huruf atau angka.';
    END IF;

    -- Rate limit failed join attempts: max 8 attempts per 60s window -> 45s cooldown
    INSERT INTO public.room_action_limits (user_id, action_type, window_started_at, attempt_count, last_action_at, blocked_until)
    VALUES (v_prof.id, 'join_attempt', v_now, 0, v_now, NULL)
    ON CONFLICT (user_id, action_type) DO NOTHING;

    SELECT * INTO v_limit
    FROM public.room_action_limits
    WHERE user_id = v_prof.id AND action_type = 'join_attempt'
    FOR UPDATE;

    IF v_limit.blocked_until IS NOT NULL AND v_limit.blocked_until > v_now THEN
        RAISE EXCEPTION 'RATE_LIMITED: Terlalu banyak percobaan kode room. Tunggu sebentar sebelum mencoba lagi.';
    END IF;

    SELECT * INTO v_room
    FROM public.listening_rooms
    WHERE room_code = v_code
    ORDER BY created_at DESC
    LIMIT 1
    FOR UPDATE;

    IF NOT FOUND THEN
        IF v_limit.window_started_at < (v_now - INTERVAL '60 seconds') THEN
            UPDATE public.room_action_limits
            SET window_started_at = v_now, attempt_count = 1, last_action_at = v_now, blocked_until = NULL
            WHERE user_id = v_prof.id AND action_type = 'join_attempt';
        ELSE
            UPDATE public.room_action_limits
            SET attempt_count = v_limit.attempt_count + 1,
                last_action_at = v_now,
                blocked_until = CASE WHEN v_limit.attempt_count + 1 >= 8 THEN v_now + INTERVAL '45 seconds' ELSE NULL END
            WHERE user_id = v_prof.id AND action_type = 'join_attempt';
        END IF;
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room dengan kode tersebut tidak ditemukan atau tidak valid.';
    END IF;

    IF v_room.status = 'active' AND v_room.expires_at <= v_now THEN
        UPDATE public.listening_rooms
        SET status = 'expired', closed_at = COALESCE(closed_at, v_now), playback_status = 'stopped'
        WHERE id = v_room.id
        RETURNING * INTO v_room;
    END IF;

    IF v_room.status = 'expired' THEN
        RAISE EXCEPTION 'ROOM_EXPIRED: Room ini telah kedaluwarsa dan tidak dapat dimasuki lagi.';
    END IF;

    IF v_room.status = 'closed' THEN
        RAISE EXCEPTION 'ROOM_CLOSED: Room ini sudah ditutup oleh host.';
    END IF;

    -- Verify host membership still exists
    IF NOT EXISTS (
        SELECT 1 FROM public.room_members hm
        WHERE hm.room_id = v_room.id AND hm.user_id = v_room.host_id
    ) THEN
        UPDATE public.listening_rooms
        SET status = 'closed', closed_at = COALESCE(closed_at, v_now), playback_status = 'stopped'
        WHERE id = v_room.id;
        RAISE EXCEPTION 'ROOM_CLOSED: Room ini sudah tidak memiliki host aktif.';
    END IF;

    -- Successful code match -> reset join rate limit counter
    UPDATE public.room_action_limits
    SET attempt_count = 0, blocked_until = NULL, last_action_at = v_now
    WHERE user_id = v_prof.id AND action_type = 'join_attempt';

    v_role := CASE WHEN v_room.host_id = v_prof.id THEN 'host' ELSE 'listener' END;

    INSERT INTO public.room_members (room_id, user_id, display_name, avatar_url, role, joined_at, last_seen_at, is_online)
    VALUES (
        v_room.id,
        v_prof.id,
        COALESCE(NULLIF(btrim(v_prof.full_name), ''), 'Pendengar Sorevia'),
        COALESCE(v_prof.avatar_url, ''),
        v_role,
        v_now,
        v_now,
        TRUE
    )
    ON CONFLICT (room_id, user_id) DO UPDATE
    SET
        display_name = EXCLUDED.display_name,
        avatar_url = EXCLUDED.avatar_url,
        role = CASE WHEN v_room.host_id = v_prof.id THEN 'host' ELSE public.room_members.role END,
        last_seen_at = v_now,
        is_online = TRUE
    RETURNING * INTO v_member;

    RETURN jsonb_build_object(
        'room', to_jsonb(v_room),
        'member', to_jsonb(v_member),
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.join_listening_room(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.join_listening_room(TEXT) TO authenticated;

-- 13H. RPC: GET_ROOM_SNAPSHOT (Member-only consistent state + server_now)
CREATE OR REPLACE FUNCTION public.get_room_snapshot(p_room_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
    v_members JSONB;
    v_queue JSONB;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    IF NOT public.is_room_member(p_room_id) THEN
        RAISE EXCEPTION 'FORBIDDEN: Anda bukan anggota room ini.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.status = 'active' AND v_room.expires_at <= v_now THEN
        UPDATE public.listening_rooms
        SET status = 'expired', closed_at = COALESCE(closed_at, v_now), playback_status = 'stopped'
        WHERE id = v_room.id
        RETURNING * INTO v_room;
    END IF;

    SELECT COALESCE(jsonb_agg(to_jsonb(m) ORDER BY m.joined_at ASC), '[]'::jsonb)
    INTO v_members
    FROM public.room_members m
    WHERE m.room_id = p_room_id;

    SELECT COALESCE(jsonb_agg(to_jsonb(q) ORDER BY q.position ASC, q.created_at ASC), '[]'::jsonb)
    INTO v_queue
    FROM public.room_queue q
    WHERE q.room_id = p_room_id;

    RETURN jsonb_build_object(
        'room', to_jsonb(v_room),
        'members', v_members,
        'queue', v_queue,
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.get_room_snapshot(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_room_snapshot(UUID) TO authenticated;

-- 13I. RPC: UPDATE_ROOM_PLAYBACK (Host-only + Server Timestamp)
CREATE OR REPLACE FUNCTION public.update_room_playback(
    p_room_id UUID,
    p_current_track_id TEXT,
    p_current_track_metadata JSONB,
    p_playback_status TEXT,
    p_playback_position BIGINT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.host_id <> v_uid THEN
        RAISE EXCEPTION 'HOST_ONLY: Hanya host yang dapat mengontrol pemutaran di room ini.';
    END IF;

    IF v_room.status <> 'active' OR v_room.expires_at <= v_now THEN
        RAISE EXCEPTION 'ROOM_CLOSED: Room sudah ditutup atau kedaluwarsa.';
    END IF;

    IF p_playback_status NOT IN ('playing', 'paused', 'buffering', 'stopped') THEN
        RAISE EXCEPTION 'INVALID_PLAYBACK_STATUS: Status pemutaran tidak valid.';
    END IF;

    UPDATE public.listening_rooms
    SET
        current_track_id = COALESCE(NULLIF(btrim(p_current_track_id), ''), current_track_id),
        current_track_metadata = COALESCE(p_current_track_metadata, current_track_metadata),
        playback_status = p_playback_status,
        playback_position = GREATEST(COALESCE(p_playback_position, 0), 0),
        playback_started_at = CASE WHEN p_playback_status = 'playing' THEN v_now ELSE NULL END,
        updated_at = v_now
    WHERE id = p_room_id
    RETURNING * INTO v_room;

    RETURN jsonb_build_object(
        'room', to_jsonb(v_room),
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.update_room_playback(UUID, TEXT, JSONB, TEXT, BIGINT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.update_room_playback(UUID, TEXT, JSONB, TEXT, BIGINT) TO authenticated;

-- 13J. RPC: MANAGE_ROOM_QUEUE (Host-only atomic queue mutations)
CREATE OR REPLACE FUNCTION public.manage_room_queue(
    p_room_id UUID,
    p_action TEXT,
    p_queue_item_id UUID DEFAULT NULL,
    p_track_id TEXT DEFAULT NULL,
    p_track_metadata JSONB DEFAULT NULL,
    p_from_position INT DEFAULT NULL,
    p_to_position INT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
    v_max_pos INT;
    v_target public.room_queue%ROWTYPE;
    v_insert_pos INT;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.host_id <> v_uid THEN
        RAISE EXCEPTION 'HOST_ONLY: Hanya host yang dapat mengubah antrean room.';
    END IF;

    IF v_room.status <> 'active' OR v_room.expires_at <= v_now THEN
        RAISE EXCEPTION 'ROOM_CLOSED: Room sudah tidak aktif.';
    END IF;

    CASE p_action
        WHEN 'add' THEN
            IF btrim(COALESCE(p_track_id, '')) = '' OR p_track_metadata IS NULL THEN
                RAISE EXCEPTION 'INVALID_TRACK: Metadata lagu tidak lengkap.';
            END IF;
            SELECT COALESCE(MAX(position), -1) + 1 INTO v_max_pos FROM public.room_queue WHERE room_id = p_room_id;
            INSERT INTO public.room_queue (room_id, track_id, track_metadata, position, added_by)
            VALUES (p_room_id, btrim(p_track_id), p_track_metadata, v_max_pos, v_uid);

        WHEN 'play_next' THEN
            IF btrim(COALESCE(p_track_id, '')) = '' OR p_track_metadata IS NULL THEN
                RAISE EXCEPTION 'INVALID_TRACK: Metadata lagu tidak lengkap.';
            END IF;
            SELECT COALESCE(position, -1) + 1 INTO v_insert_pos
            FROM public.room_queue
            WHERE room_id = p_room_id AND track_id = v_room.current_track_id
            ORDER BY position ASC
            LIMIT 1;
            IF v_insert_pos IS NULL THEN
                v_insert_pos := 0;
            END IF;
            UPDATE public.room_queue
            SET position = position + 1
            WHERE room_id = p_room_id AND position >= v_insert_pos;
            INSERT INTO public.room_queue (room_id, track_id, track_metadata, position, added_by)
            VALUES (p_room_id, btrim(p_track_id), p_track_metadata, v_insert_pos, v_uid);

        WHEN 'remove' THEN
            IF p_queue_item_id IS NULL THEN
                RAISE EXCEPTION 'INVALID_QUEUE_ITEM: Item antrean tidak ditemukan.';
            END IF;
            DELETE FROM public.room_queue WHERE id = p_queue_item_id AND room_id = p_room_id;

        WHEN 'move' THEN
            IF p_from_position IS NULL OR p_to_position IS NULL THEN
                RAISE EXCEPTION 'INVALID_MOVE: Posisi pemindahan tidak valid.';
            END IF;
            SELECT * INTO v_target
            FROM public.room_queue
            WHERE room_id = p_room_id AND position = p_from_position
            LIMIT 1;
            IF FOUND AND p_from_position <> p_to_position THEN
                IF p_from_position < p_to_position THEN
                    UPDATE public.room_queue
                    SET position = position - 1
                    WHERE room_id = p_room_id AND position > p_from_position AND position <= p_to_position;
                ELSE
                    UPDATE public.room_queue
                    SET position = position + 1
                    WHERE room_id = p_room_id AND position >= p_to_position AND position < p_from_position;
                END IF;
                UPDATE public.room_queue SET position = p_to_position WHERE id = v_target.id;
            END IF;

        WHEN 'clear' THEN
            DELETE FROM public.room_queue
            WHERE room_id = p_room_id
              AND (v_room.current_track_id IS NULL OR track_id <> v_room.current_track_id);

        ELSE
            RAISE EXCEPTION 'INVALID_ACTION: Aksi antrean tidak dikenal.';
    END CASE;

    -- Re-compact contiguous 0..N-1 positions atomically
    WITH ordered AS (
        SELECT id, (ROW_NUMBER() OVER (ORDER BY position ASC, created_at ASC) - 1)::INT AS new_pos
        FROM public.room_queue
        WHERE room_id = p_room_id
    )
    UPDATE public.room_queue rq
    SET position = ordered.new_pos
    FROM ordered
    WHERE rq.id = ordered.id AND rq.position <> ordered.new_pos;

    RETURN jsonb_build_object('ok', TRUE, 'server_now', v_now);
END;
$$;

REVOKE ALL ON FUNCTION public.manage_room_queue(UUID, TEXT, UUID, TEXT, JSONB, INT, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.manage_room_queue(UUID, TEXT, UUID, TEXT, JSONB, INT, INT) TO authenticated;

-- 13K. RPC: SEND_ROOM_MESSAGE (Live Chat Realtime + Anti-Spam + 500-char limit)
CREATE OR REPLACE FUNCTION public.send_room_message(
    p_room_id UUID,
    p_message TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
    v_member public.room_members%ROWTYPE;
    v_limit public.room_action_limits%ROWTYPE;
    v_clean_msg TEXT;
    v_msg public.room_messages%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.status <> 'active' OR v_room.expires_at <= v_now THEN
        RAISE EXCEPTION 'ROOM_CLOSED: Room sudah ditutup; chat tidak lagi menerima pesan baru.';
    END IF;

    SELECT * INTO v_member FROM public.room_members WHERE room_id = p_room_id AND user_id = v_uid;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'FORBIDDEN: Anda bukan anggota room ini.';
    END IF;

    -- Strip ASCII control characters except newline/tab, then trim
    v_clean_msg := btrim(regexp_replace(COALESCE(p_message, ''), '[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]', '', 'g'));
    IF char_length(v_clean_msg) < 1 THEN
        RAISE EXCEPTION 'EMPTY_MESSAGE: Pesan tidak boleh kosong.';
    END IF;
    IF char_length(v_clean_msg) > 500 THEN
        RAISE EXCEPTION 'MESSAGE_TOO_LONG: Pesan maksimal 500 karakter.';
    END IF;

    -- Anti-spam rate limit: minimum 400ms cooldown and max 10 messages per 10 seconds
    INSERT INTO public.room_action_limits (user_id, action_type, window_started_at, attempt_count, last_action_at, blocked_until)
    VALUES (v_uid, 'chat_send', v_now, 0, v_now - INTERVAL '10 seconds', NULL)
    ON CONFLICT (user_id, action_type) DO NOTHING;

    SELECT * INTO v_limit
    FROM public.room_action_limits
    WHERE user_id = v_uid AND action_type = 'chat_send'
    FOR UPDATE;

    IF v_limit.blocked_until IS NOT NULL AND v_limit.blocked_until > v_now THEN
        RAISE EXCEPTION 'CHAT_RATE_LIMITED: Mengirim pesan terlalu cepat. Tunggu beberapa detik.';
    END IF;

    IF v_limit.attempt_count > 0 AND v_limit.last_action_at > (v_now - INTERVAL '400 milliseconds') THEN
        RAISE EXCEPTION 'CHAT_RATE_LIMITED: Mengirim pesan terlalu cepat. Tunggu sebentar.';
    END IF;

    IF v_limit.window_started_at < (v_now - INTERVAL '10 seconds') THEN
        UPDATE public.room_action_limits
        SET window_started_at = v_now, attempt_count = 1, last_action_at = v_now, blocked_until = NULL
        WHERE user_id = v_uid AND action_type = 'chat_send';
    ELSE
        UPDATE public.room_action_limits
        SET attempt_count = v_limit.attempt_count + 1,
            last_action_at = v_now,
            blocked_until = CASE WHEN v_limit.attempt_count + 1 > 10 THEN v_now + INTERVAL '8 seconds' ELSE NULL END
        WHERE user_id = v_uid AND action_type = 'chat_send';
        IF v_limit.attempt_count + 1 > 10 THEN
            RAISE EXCEPTION 'CHAT_RATE_LIMITED: Terlalu banyak pesan dalam 10 detik. Tunggu sebentar.';
        END IF;
    END IF;

    INSERT INTO public.room_messages (
        room_id,
        sender_id,
        sender_name,
        sender_avatar,
        sender_role,
        message,
        created_at
    )
    VALUES (
        p_room_id,
        v_uid,
        COALESCE(NULLIF(btrim(v_member.display_name), ''), 'Pendengar Sorevia'),
        COALESCE(v_member.avatar_url, ''),
        v_member.role,
        v_clean_msg,
        v_now
    )
    RETURNING * INTO v_msg;

    RETURN jsonb_build_object(
        'message', to_jsonb(v_msg),
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.send_room_message(UUID, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_room_message(UUID, TEXT) TO authenticated;

-- 13L. RPC: LEAVE / CLOSE / KICK / HEARTBEAT
CREATE OR REPLACE FUNCTION public.close_listening_room(p_room_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.host_id <> v_uid THEN
        RAISE EXCEPTION 'HOST_ONLY: Hanya host yang dapat menutup room.';
    END IF;

    UPDATE public.listening_rooms
    SET
        status = 'closed',
        closed_at = COALESCE(closed_at, v_now),
        playback_status = 'stopped',
        playback_started_at = NULL,
        updated_at = v_now
    WHERE id = p_room_id
    RETURNING * INTO v_room;

    UPDATE public.room_members
    SET is_online = FALSE, last_seen_at = v_now
    WHERE room_id = p_room_id AND user_id = v_uid;

    RETURN jsonb_build_object('room', to_jsonb(v_room), 'server_now', v_now);
END;
$$;

REVOKE ALL ON FUNCTION public.close_listening_room(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.close_listening_room(UUID) TO authenticated;

CREATE OR REPLACE FUNCTION public.leave_listening_room(p_room_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RETURN jsonb_build_object('closed', TRUE, 'server_now', v_now);
    END IF;

    -- Explicit policy: if the Host leaves an active room, the room closes cleanly and timer stops at closed_at
    IF v_room.host_id = v_uid THEN
        UPDATE public.listening_rooms
        SET
            status = CASE WHEN status = 'active' THEN 'closed' ELSE status END,
            closed_at = COALESCE(closed_at, v_now),
            playback_status = 'stopped',
            playback_started_at = NULL,
            updated_at = v_now
        WHERE id = p_room_id
        RETURNING * INTO v_room;

        UPDATE public.room_members
        SET is_online = FALSE, last_seen_at = v_now
        WHERE room_id = p_room_id AND user_id = v_uid;

        RETURN jsonb_build_object('closed', TRUE, 'room', to_jsonb(v_room), 'server_now', v_now);
    END IF;

    DELETE FROM public.room_members
    WHERE room_id = p_room_id AND user_id = v_uid;

    RETURN jsonb_build_object('closed', FALSE, 'server_now', v_now);
END;
$$;

REVOKE ALL ON FUNCTION public.leave_listening_room(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.leave_listening_room(UUID) TO authenticated;

CREATE OR REPLACE FUNCTION public.kick_room_member(
    p_room_id UUID,
    p_target_user_id UUID
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.host_id <> v_uid THEN
        RAISE EXCEPTION 'HOST_ONLY: Hanya host yang dapat mengeluarkan anggota.';
    END IF;

    IF p_target_user_id = v_uid THEN
        RAISE EXCEPTION 'INVALID_TARGET: Host tidak dapat mengeluarkan dirinya sendiri.';
    END IF;

    DELETE FROM public.room_members
    WHERE room_id = p_room_id AND user_id = p_target_user_id;

    RETURN jsonb_build_object('ok', TRUE, 'server_now', v_now);
END;
$$;

REVOKE ALL ON FUNCTION public.kick_room_member(UUID, UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.kick_room_member(UUID, UUID) TO authenticated;

CREATE OR REPLACE FUNCTION public.heartbeat_room_member(p_room_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_now TIMESTAMPTZ := NOW();
    v_room public.listening_rooms%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'UNAUTHORIZED: Pengguna harus masuk terlebih dahulu.';
    END IF;

    IF NOT public.is_room_member(p_room_id) THEN
        RAISE EXCEPTION 'FORBIDDEN: Anda tidak lagi terdaftar di room ini.';
    END IF;

    SELECT * INTO v_room FROM public.listening_rooms WHERE id = p_room_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ROOM_NOT_FOUND: Room tidak ditemukan.';
    END IF;

    IF v_room.status = 'active' AND v_room.expires_at <= v_now THEN
        UPDATE public.listening_rooms
        SET status = 'expired', closed_at = COALESCE(closed_at, v_now), playback_status = 'stopped'
        WHERE id = p_room_id
        RETURNING * INTO v_room;
    END IF;

    IF v_room.status = 'active' THEN
        UPDATE public.room_members
        SET last_seen_at = v_now, is_online = TRUE
        WHERE room_id = p_room_id AND user_id = v_uid;

        UPDATE public.room_members
        SET is_online = FALSE
        WHERE room_id = p_room_id
          AND user_id <> v_uid
          AND is_online = TRUE
          AND last_seen_at < (v_now - INTERVAL '45 seconds');
    END IF;

    RETURN jsonb_build_object(
        'room', to_jsonb(v_room),
        'server_now', v_now
    );
END;
$$;

REVOKE ALL ON FUNCTION public.heartbeat_room_member(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.heartbeat_room_member(UUID) TO authenticated;

-- 13M. ENABLE SUPABASE REALTIME PUBLICATION FOR PHASE 9 TABLES
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        BEGIN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.listening_rooms;
        EXCEPTION WHEN duplicate_object THEN NULL;
        END;
        BEGIN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.room_members;
        EXCEPTION WHEN duplicate_object THEN NULL;
        END;
        BEGIN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.room_queue;
        EXCEPTION WHEN duplicate_object THEN NULL;
        END;
        BEGIN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.room_messages;
        EXCEPTION WHEN duplicate_object THEN NULL;
        END;
    END IF;
END $$;

