package com.example.data.domain

import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.GenreCategory
import com.example.data.model.ListeningHistoryEntry
import com.example.data.model.LivePerformanceItem
import com.example.data.model.MoodCategory
import com.example.data.model.MusicVideoItem
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongMix

data class PersonalizedAndalanResult(
    val sectionTitle: String,
    val subtitle: String,
    val isPersonalized: Boolean,
    val songs: List<Song>
)

data class PersonalizedListenersResult(
    val subtitle: String,
    val songs: List<Song>,
    val featuredArtists: List<Artist>
)

object HomeDiscoveryEngine {

    val MOODS: List<MoodCategory> = listOf(
        MoodCategory("happy", "Happy", "Nada cerah penuh semangat", listOf("happy upbeat pop songs", "lagu ceria semangat"), "HAPPY"),
        MoodCategory("sad", "Sad", "Lagu sendu & emosional", listOf("sad emotional songs indonesia", "lagu galau sedih"), "SAD"),
        MoodCategory("chill", "Chill", "Santai tanpa terburu-buru", listOf("chill vibes playlist 2026", "lagu santai indie"), "CHILL"),
        MoodCategory("relaxing", "Relaxing", "Menenangkan pikiran seharian", listOf("relaxing acoustic instrumental", "musik relaksasi tenang"), "RELAX"),
        MoodCategory("romantic", "Romantic", "Melodi hangat penuh rasa", listOf("romantic love songs", "lagu romantis indonesia"), "ROMANCE"),
        MoodCategory("energetic", "Energetic", "Tempo cepat pembakar energi", listOf("energetic dance pop workout", "lagu upbeat semangat"), "ENERGY"),
        MoodCategory("focus", "Focus", "Instrumental & ritme kerja", listOf("deep focus instrumental beats", "musik fokus kerja"), "FOCUS"),
        MoodCategory("study", "Study", "Latar belajar yang jernih", listOf("study lofi beats calm", "musik belajar tenang"), "STUDY"),
        MoodCategory("sleep", "Sleep", "Alunan lembut pengantar tidur", listOf("sleep ambient soft piano", "musik pengantar tidur tenang"), "SLEEP"),
        MoodCategory("rainy_day", "Rainy Day", "Teman rintik hujan & kopi", listOf("rainy day acoustic songs", "lagu hujan indonesia"), "RAINY"),
        MoodCategory("nostalgic", "Nostalgic", "Kenangan musik lintas masa", listOf("nostalgia 2000an indonesia", "classic nostalgic hits"), "NOSTALGIA"),
        MoodCategory("party", "Party", "Irama meriah suasana malam", listOf("party dance hits remix", "lagu pesta club hits"), "PARTY"),
        MoodCategory("workout", "Workout", "Beat kuat untuk latihan", listOf("workout gym motivation music", "lagu olahraga lari"), "WORKOUT"),
        MoodCategory("acoustic", "Acoustic", "Petikan gitar & vokal intim", listOf("acoustic stripped sessions", "lagu akustik indonesia"), "ACOUSTIC"),
        MoodCategory("late_night", "Late Night", "Suasana tenang larut malam", listOf("late night r&b chill", "lagu malam tenang"), "NIGHT")
    )

    val GENRES: List<GenreCategory> = listOf(
        GenreCategory(
            id = "pop",
            name = "Pop",
            description = "Melodi populer global & terkini",
            queries = listOf("Pop Hits 2026", "Best Pop Songs", "Top Global Pop Music", "Popular Pop Singles"),
            emblemTag = "POP"
        ),
        GenreCategory(
            id = "indie_pop",
            name = "Indie Pop",
            description = "Eksplorasi manis & segar",
            queries = listOf("Indie Pop Hits", "Best Indie Pop Songs", "Dream Pop Indie", "Indie Pop Indonesia"),
            emblemTag = "INDIE"
        ),
        GenreCategory(
            id = "rnb",
            name = "R&B",
            description = "Groove halus & vokal penuh jiwa",
            queries = listOf("R&B Soul Hits", "Contemporary R&B 2026", "Best R&B Slow Jams", "Modern R&B Songs"),
            emblemTag = "R&B"
        ),
        GenreCategory(
            id = "hiphop",
            name = "Hip-Hop",
            description = "Beat tegas & ritme urban",
            queries = listOf("Hip-Hop Hits 2026", "Classic Hip-Hop Beats", "Best Hip-Hop Tracks", "Melodic Hip-Hop"),
            emblemTag = "HIP-HOP"
        ),
        GenreCategory(
            id = "rap",
            name = "Rap",
            description = "Rima cepat & lirik tajam",
            queries = listOf("Top Rap Songs 2026", "Rap Essentials Hits", "Best Rap Music", "Hip Hop Rap Indonesia"),
            emblemTag = "RAP"
        ),
        GenreCategory(
            id = "rock",
            name = "Rock",
            description = "Riff gitar ikonik & drum bertenaga",
            queries = listOf("Classic Rock Hits", "Modern Rock Anthems", "Best Rock Songs", "Rock Band Hits Indonesia"),
            emblemTag = "ROCK"
        ),
        GenreCategory(
            id = "alternative_rock",
            name = "Alternative Rock",
            description = "Distorsi atmosferik & jujur",
            queries = listOf("Alternative Rock Hits", "90s 2000s Alternative Rock", "Indie Alternative Rock", "Best Alt Rock Songs"),
            emblemTag = "ALT ROCK"
        ),
        GenreCategory(
            id = "jazz",
            name = "Jazz",
            description = "Improvisasi hangat & brass elegan",
            queries = listOf("Smooth Jazz Essentials", "Modern Jazz Quartet", "Vocal Jazz Classics", "Jazz Indonesia Hits"),
            emblemTag = "JAZZ"
        ),
        GenreCategory(
            id = "blues",
            name = "Blues",
            description = "Ekspresi gitar penuh rasa",
            queries = listOf("Classic Blues Guitar", "Modern Blues Soul", "Best Blues Songs", "Acoustic Delta Blues"),
            emblemTag = "BLUES"
        ),
        GenreCategory(
            id = "classical",
            name = "Classical",
            description = "Orkestra & komposisi abadi",
            queries = listOf("Classical Piano Masterpieces", "Symphony Orchestra Classics", "Best Classical Music", "Violin Concerto Classics"),
            emblemTag = "CLASSICAL"
        ),
        GenreCategory(
            id = "electronic",
            name = "Electronic",
            description = "Sintesis modern & tekstur digital",
            queries = listOf("Electronic Chill Music", "Best Electronic Tracks 2026", "Ambient Electronic Beats", "Synthwave Electronic"),
            emblemTag = "ELECTRO"
        ),
        GenreCategory(
            id = "edm",
            name = "EDM",
            description = "Drop festival & euforia panggung",
            queries = listOf("EDM Festival Hits", "Best EDM Tracks 2026", "Dance Electronic Anthems", "Progressive House EDM"),
            emblemTag = "EDM"
        ),
        GenreCategory(
            id = "house",
            name = "House",
            description = "Ketukan 4/4 hangat & groovy",
            queries = listOf("Deep House Chill", "Tropical House Hits", "Classic House Music", "Melodic House Mix"),
            emblemTag = "HOUSE"
        ),
        GenreCategory(
            id = "techno",
            name = "Techno",
            description = "Ritme hipnotik & bass dalam",
            queries = listOf("Melodic Techno Tracks", "Minimal Techno Beats", "Underground Techno Music", "Peak Time Techno"),
            emblemTag = "TECHNO"
        ),
        GenreCategory(
            id = "lofi",
            name = "Lo-fi",
            description = "Beat lembut bernuansa hangat",
            queries = listOf("Lo-fi Hip Hop Beats", "Chill Lo-fi Study Music", "Late Night Lo-fi", "Lo-fi Instrumental Relax"),
            emblemTag = "LO-FI"
        ),
        GenreCategory(
            id = "acoustic",
            name = "Acoustic",
            description = "Instrumen organik tanpa filter",
            queries = listOf("Acoustic Guitar Covers", "Best Acoustic Songs", "Unplugged Acoustic Hits", "Lagu Akustik Indonesia"),
            emblemTag = "ACOUSTIC"
        ),
        GenreCategory(
            id = "folk",
            name = "Folk",
            description = "Cerita puitis & harmoni alami",
            queries = listOf("Indie Folk Essentials", "Acoustic Folk Songs", "Modern Folk Ballads", "Folk Indonesia Musik"),
            emblemTag = "FOLK"
        ),
        GenreCategory(
            id = "country",
            name = "Country",
            description = "Kisah klasik & gitar akustik",
            queries = listOf("Modern Country Hits", "Classic Country Songs", "Acoustic Country Music", "Country Pop Hits"),
            emblemTag = "COUNTRY"
        ),
        GenreCategory(
            id = "reggae",
            name = "Reggae",
            description = "Ritme santai pulau & bass hangat",
            queries = listOf("Classic Reggae Roots", "Modern Reggae Vibes", "Best Reggae Songs", "Reggae Ska Indonesia"),
            emblemTag = "REGGAE"
        ),
        GenreCategory(
            id = "metal",
            name = "Metal",
            description = "Energi intens & riff cepat",
            queries = listOf("Heavy Metal Classics", "Modern Metalcore Rock", "Best Metal Songs", "Melodic Metal Anthems"),
            emblemTag = "METAL"
        ),
        GenreCategory(
            id = "kpop",
            name = "K-Pop",
            description = "Hit Korea penuh koreografi & hooks",
            queries = listOf("K-Pop Hits 2026", "Best K-Pop Songs", "K-Pop R&B Ballads", "Popular Korean Pop"),
            emblemTag = "K-POP"
        ),
        GenreCategory(
            id = "jpop",
            name = "J-Pop",
            description = "City pop, anime OST, & pop Jepang",
            queries = listOf("J-Pop Hits 2026", "Japanese City Pop Classics", "Best J-Pop Anime Songs", "Modern J-Pop Tracks"),
            emblemTag = "J-POP"
        ),
        GenreCategory(
            id = "dangdut",
            name = "Dangdut",
            description = "Cengkok khas & gendang Nusantara",
            queries = listOf("Lagu Dangdut Terpopuler", "Dangdut Koplo Hits", "Dangdut Klasik Terbaik", "Dangdut Terbaru 2026"),
            emblemTag = "DANGDUT"
        ),
        GenreCategory(
            id = "pop_indonesia",
            name = "Pop Indonesia",
            description = "Karya terbaik musisi tanah air",
            queries = listOf("Pop Indonesia Terbaik", "Lagu Indonesia Populer 2026", "Lagu Galau Pop Indonesia", "Top Hits Pop Indonesia"),
            emblemTag = "POP ID"
        ),
        GenreCategory(
            id = "keroncong",
            name = "Keroncong",
            description = "Warisan musikal lembut Nusantara",
            queries = listOf("Lagu Keroncong Asli", "Keroncong Modern Indonesia", "Keroncong Klasik Nusantara", "Musik Keroncong Terbaik"),
            emblemTag = "KERONCONG"
        )
    )

    fun curateArtistsForYou(
        allArtists: List<Artist>,
        allSongs: List<Song>,
        favoriteSongs: List<Song>,
        history: List<ListeningHistoryEntry>,
        searchHistory: List<String>
    ): List<Artist> {
        if (allArtists.isEmpty()) return emptyList()
        val songMap = allSongs.associateBy { it.id }
        val playCountByArtist = mutableMapOf<String, Int>()
        history.forEach { entry ->
            val artist = songMap[entry.songId]?.artistName?.lowercase()?.trim() ?: return@forEach
            playCountByArtist[artist] = (playCountByArtist[artist] ?: 0) + 2
        }
        favoriteSongs.forEach { song ->
            val artist = song.artistName.lowercase().trim()
            playCountByArtist[artist] = (playCountByArtist[artist] ?: 0) + 3
        }
        val searchLower = searchHistory.map { it.lowercase() }

        return allArtists.sortedByDescending { artist ->
            val key = artist.name.lowercase().trim()
            var score = playCountByArtist[key] ?: 0
            if (artist.isFollowed) score += 5
            if (searchLower.any { q -> key.contains(q) || q.contains(key) }) score += 4
            if (!artist.imageUrl.isNullOrBlank()) score += 1
            score
        }.take(14)
    }

    fun curateAndalanmu(
        allSongs: List<Song>,
        favoriteSongs: List<Song>,
        history: List<ListeningHistoryEntry>,
        searchHistory: List<String>
    ): PersonalizedAndalanResult {
        val songMap = allSongs.associateBy { it.id }
        val hasPersonalActivity = history.isNotEmpty() || favoriteSongs.isNotEmpty() || searchHistory.isNotEmpty()

        if (!hasPersonalActivity) {
            val popular = allSongs.filter { it.isPopular || !it.isLocal }.ifEmpty { allSongs }.take(10)
            return PersonalizedAndalanResult(
                sectionTitle = "Andalanmu",
                subtitle = "Rekomendasi populer untuk memulai aktivitas mendengarkan",
                isPersonalized = false,
                songs = popular
            )
        }

        val freqMap = mutableMapOf<String, Int>()
        val topArtists = mutableMapOf<String, Int>()
        val topGenres = mutableMapOf<String, Int>()

        history.forEachIndexed { idx, entry ->
            val song = songMap[entry.songId] ?: return@forEachIndexed
            val recencyBonus = (history.size - idx).coerceAtLeast(1)
            freqMap[song.id] = (freqMap[song.id] ?: 0) + 2 + recencyBonus
            val art = song.artistName.lowercase()
            topArtists[art] = (topArtists[art] ?: 0) + 2
            val gen = song.genre.lowercase()
            topGenres[gen] = (topGenres[gen] ?: 0) + 1
        }

        favoriteSongs.forEach { fav ->
            freqMap[fav.id] = (freqMap[fav.id] ?: 0) + 5
            val art = fav.artistName.lowercase()
            topArtists[art] = (topArtists[art] ?: 0) + 3
            val gen = fav.genre.lowercase()
            topGenres[gen] = (topGenres[gen] ?: 0) + 2
        }

        val searchTerms = searchHistory.map { it.lowercase() }

        val ranked = allSongs.sortedByDescending { song ->
            var score = freqMap[song.id] ?: 0
            score += topArtists[song.artistName.lowercase()] ?: 0
            score += topGenres[song.genre.lowercase()] ?: 0
            if (searchTerms.any { q ->
                    song.title.lowercase().contains(q) || song.artistName.lowercase().contains(q)
                }
            ) {
                score += 4
            }
            if (song.isPopular) score += 1
            score
        }.distinctBy { it.id }.take(12)

        return PersonalizedAndalanResult(
            sectionTitle = "Andalanmu",
            subtitle = "Dipilih dari lagu paling sering diputar, favorit, dan artis pilihanmu",
            isPersonalized = true,
            songs = ranked
        )
    }

    fun curateListenersSection(
        allSongs: List<Song>,
        allArtists: List<Artist>,
        favoriteSongs: List<Song>,
        history: List<ListeningHistoryEntry>
    ): PersonalizedListenersResult {
        val songMap = allSongs.associateBy { it.id }
        val frequentSongs = history
            .groupingBy { it.songId }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .mapNotNull { songMap[it.key] }

        val combinedSongs = (frequentSongs + favoriteSongs + allSongs.filter { it.isPopular })
            .distinctBy { it.id }
            .take(10)

        val frequentArtistNames = combinedSongs.map { it.artistName.lowercase() }.toSet()
        val matchedArtists = allArtists
            .sortedByDescending { if (frequentArtistNames.contains(it.name.lowercase())) 1 else 0 }
            .take(6)

        val subtitle = if (frequentSongs.isNotEmpty() || favoriteSongs.isNotEmpty()) {
            "Lagu dan artis yang paling akrab dengan sesi mendengarkanmu"
        } else {
            "Pilihan kurasi lagu dan artis untuk menemani harimu"
        }

        return PersonalizedListenersResult(
            subtitle = subtitle,
            songs = combinedSongs,
            featuredArtists = matchedArtists
        )
    }

    fun buildSongMixes(
        allSongs: List<Song>,
        favoriteSongs: List<Song>,
        recentSongs: List<Song>,
        editorialPlaylists: List<Playlist>
    ): List<SongMix> {
        if (allSongs.isEmpty()) return emptyList()
        val songMap = allSongs.associateBy { it.id }
        val mixes = mutableListOf<SongMix>()

        if (recentSongs.isNotEmpty() || favoriteSongs.isNotEmpty()) {
            val personal = (recentSongs + favoriteSongs).distinctBy { it.id }.take(12)
            if (personal.size >= 2) {
                mixes.add(
                    SongMix(
                        id = "mix_personal",
                        title = "Mix Putaran Pribadi",
                        subtitle = "Gabungan lagu favorit dan riwayat putarmu",
                        badge = "PERSONAL MIX",
                        coverUrl = personal.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                        songs = personal
                    )
                )
            }
        }

        // Group by dominant genres present in loaded catalog
        val genreGroups = allSongs
            .filter { it.genre.isNotBlank() && !it.genre.equals("Musik Online", ignoreCase = true) }
            .groupBy { it.genre.trim() }
            .entries
            .sortedByDescending { it.value.size }
            .take(4)

        genreGroups.forEachIndexed { idx, (genreName, genreSongs) ->
            val uniqueSongs = genreSongs.distinctBy { it.id }
            if (uniqueSongs.size >= 2) {
                mixes.add(
                    SongMix(
                        id = "mix_genre_${idx}_${genreName.lowercase().replace(' ', '_')}",
                        title = "Mix $genreName",
                        subtitle = "Kurasi lagu bernuansa $genreName dari katalog aktif",
                        badge = "GENRE MIX",
                        coverUrl = uniqueSongs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                        songs = uniqueSongs.take(15)
                    )
                )
            }
        }

        // Group by top artist with >= 2 songs
        val artistMixes = allSongs
            .groupBy { it.artistName }
            .entries
            .filter { it.key.isNotBlank() && it.value.size >= 2 }
            .sortedByDescending { it.value.size }
            .take(2)

        artistMixes.forEachIndexed { idx, (artistName, artistSongs) ->
            mixes.add(
                SongMix(
                    id = "mix_artist_$idx",
                    title = "Sorotan $artistName",
                    subtitle = "Pilihan trek dari $artistName dan kolaborasinya",
                    badge = "ARTIST MIX",
                    coverUrl = artistSongs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                    songs = artistSongs.distinctBy { it.id }.take(12)
                )
            )
        }

        // Editorial Supabase playlists if available
        editorialPlaylists.take(3).forEach { pl ->
            val resolvedSongs = pl.songIds.mapNotNull { songMap[it] }
            if (resolvedSongs.isNotEmpty()) {
                mixes.add(
                    SongMix(
                        id = "mix_pl_${pl.id}",
                        title = pl.name,
                        subtitle = pl.description.ifBlank { "Koleksi editorial SOREVIA" },
                        badge = "EDITORIAL",
                        coverUrl = pl.coverUrl ?: resolvedSongs.firstOrNull()?.coverUrl,
                        songs = resolvedSongs
                    )
                )
            }
        }

        return mixes.distinctBy { it.id }.take(8)
    }

    fun isCoverOrRemixTrack(song: Song): Boolean {
        val text = "${song.title} ${song.albumTitle}".lowercase()
        val markers = listOf(
            "remix", "cover", "versi ", "version", "rework",
            "mashup", "sped up", "slowed", "vip mix", "bootleg", "edit)"
        )
        return markers.any { text.contains(it) }
    }

    fun tagCoverOrRemix(song: Song): String {
        val text = "${song.title} ${song.albumTitle}".lowercase()
        return when {
            text.contains("remix") || text.contains("rework") || text.contains("mashup") -> "Remix"
            text.contains("cover") -> "Cover"
            else -> "Versi Alternatif"
        }
    }

    fun isLivePerformanceTrack(song: Song): Boolean {
        val text = "${song.title} ${song.albumTitle}".lowercase()
        val markers = listOf(
            "live", "concert", "konser", "acoustic session", "live session",
            "unplugged", "stage", "tiny desk", "showcase", "at ", "akustik live"
        )
        return markers.any { text.contains(it) }
    }

    fun tagLivePerformance(song: Song): String {
        val text = "${song.title} ${song.albumTitle}".lowercase()
        return when {
            text.contains("unplugged") || text.contains("acoustic") || text.contains("akustik") -> "Sesi Akustik"
            text.contains("concert") || text.contains("konser") -> "Konser Live"
            text.contains("session") -> "Studio Session"
            else -> "Live"
        }
    }

    fun toLivePerformanceItems(songs: List<Song>): List<LivePerformanceItem> {
        return songs
            .distinctBy { it.id }
            .filter { isLivePerformanceTrack(it) }
            .map { song ->
                LivePerformanceItem(
                    id = song.id,
                    title = song.title,
                    artistName = song.artistName,
                    performanceTag = tagLivePerformance(song),
                    durationMs = song.durationMs,
                    coverUrl = song.coverUrl,
                    song = song
                )
            }
    }

    fun toMusicVideoItems(songs: List<Song>): List<MusicVideoItem> {
        return songs
            .distinctBy { it.id }
            .mapNotNull { song ->
                val vid = song.resolvedVideoId ?: return@mapNotNull null
                val thumb = song.coverUrl?.takeIf { it.isNotBlank() }
                    ?: "https://i.ytimg.com/vi_webp/$vid/hqdefault.webp"
                val watchUrl = "https://youtube.com/watch?v=$vid"
                MusicVideoItem(
                    id = song.id,
                    title = song.title,
                    artistName = song.artistName,
                    durationMs = song.durationMs,
                    thumbnailUrl = thumb,
                    watchUrl = watchUrl,
                    song = song.copy(coverUrl = thumb, watchUrl = watchUrl)
                )
            }
    }

    fun sortNewReleases(songs: List<Song>): List<Song> {
        return songs
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<Song> { it.releaseYear }
                    .thenByDescending { it.isNewRelease }
            )
    }
}
