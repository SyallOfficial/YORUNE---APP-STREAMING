package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.ExploreFilter
import com.example.data.model.GenreCategory
import com.example.data.model.MoodCategory
import com.example.data.model.Song
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.EmptyState
import com.example.ui.components.FeaturedSongCard
import com.example.ui.components.GenreCategoryCard
import com.example.ui.components.Header
import com.example.ui.components.HomeSectionErrorCard
import com.example.ui.components.HomeSectionHeader
import com.example.ui.components.HomeSectionSkeletonRow
import com.example.ui.components.MoodCategoryCard
import com.example.ui.components.SearchBar
import com.example.ui.components.SongCard
import com.example.ui.components.TaggedFeaturedSongCard
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaSurfaceCard
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.SoreviaUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    uiState: SoreviaUiState,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onDismissSuggestions: () -> Unit = {},
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectCategory: (String) -> Unit = {},
    onSelectFilter: (ExploreFilter) -> Unit,
    onRefreshCatalog: () -> Unit = {},
    onRetrySection: (String) -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {},
    onOpenAlbum: (Album) -> Unit = {},
    onOpenMoodDetail: (MoodCategory) -> Unit = {},
    onOpenGenreDetail: (GenreCategory) -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFollowArtist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    onDownloadSong: (Song) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout
    val currentSongId = uiState.playerState.currentSong?.id
    val isPlaying = uiState.playerState.isPlaying
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    val trimmedQuery = uiState.searchQuery.trim()
    val queryLower = trimmedQuery.lowercase()
    val isSearchMode = queryLower.isNotEmpty()

    val hasActiveRemoteResults = isSearchMode &&
        uiState.remoteSearchQuery.equals(trimmedQuery, ignoreCase = true) &&
        (uiState.remoteSearchSongs.isNotEmpty() ||
            uiState.remoteSearchArtists.isNotEmpty() ||
            uiState.remoteSearchAlbums.isNotEmpty())

    val searchSongs = remember(
        uiState.allSongs,
        uiState.remoteSearchSongs,
        hasActiveRemoteResults,
        queryLower
    ) {
        if (!isSearchMode) {
            emptyList()
        } else if (hasActiveRemoteResults) {
            (uiState.remoteSearchSongs + uiState.allSongs.filter {
                it.title.lowercase().contains(queryLower) ||
                    it.artistName.lowercase().contains(queryLower) ||
                    it.albumTitle.lowercase().contains(queryLower)
            }).distinctBy { it.id }
        } else {
            uiState.allSongs.filter { song ->
                song.title.lowercase().contains(queryLower) ||
                    song.artistName.lowercase().contains(queryLower) ||
                    song.albumTitle.lowercase().contains(queryLower) ||
                    song.genre.lowercase().contains(queryLower)
            }
        }
    }

    val searchArtists = remember(uiState.artists, uiState.remoteSearchArtists, hasActiveRemoteResults, queryLower) {
        if (!isSearchMode) {
            emptyList()
        } else if (hasActiveRemoteResults && uiState.remoteSearchArtists.isNotEmpty()) {
            uiState.remoteSearchArtists
        } else {
            uiState.artists.filter {
                it.name.lowercase().contains(queryLower) || it.genre.lowercase().contains(queryLower)
            }
        }
    }

    val searchAlbums = remember(uiState.albums, uiState.remoteSearchAlbums, hasActiveRemoteResults, queryLower) {
        if (!isSearchMode) {
            emptyList()
        } else if (hasActiveRemoteResults && uiState.remoteSearchAlbums.isNotEmpty()) {
            uiState.remoteSearchAlbums
        } else {
            uiState.albums.filter {
                it.title.lowercase().contains(queryLower) || it.artistName.lowercase().contains(queryLower)
            }
        }
    }

    val popularSongs = remember(uiState.trendingSection.items, uiState.recommendedSongs, uiState.allSongs) {
        uiState.trendingSection.items
            .ifEmpty { uiState.recommendedSongs }
            .ifEmpty { uiState.allSongs }
            .distinctBy { it.id }
            .take(15)
    }

    val popularArtists = remember(uiState.artists) {
        uiState.artists.take(14)
    }

    val popularAlbums = remember(uiState.albums) {
        uiState.albums.take(14)
    }

    val newReleaseSongs = remember(uiState.newReleasesSection.items, uiState.newReleases) {
        uiState.newReleasesSection.items.ifEmpty { uiState.newReleases }.distinctBy { it.id }.take(15)
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("explore_screen_lazy_list"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 188.dp + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // 1. Header + Modern Liquid Glass Search Header
        item(key = "exp_header_search") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Header(
                    title = "Explore",
                    subtitle = "PENEMUAN MUSIK & PENCARIAN",
                    showBrandMark = false,
                    trailingContent = {
                        IconButton(
                            onClick = onRefreshCatalog,
                            enabled = !uiState.isRefreshingCatalog,
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlass(cornerRadius = 24.dp, highContrast = hc)
                                .testTag("explore_refresh_catalog_btn")
                        ) {
                            if (uiState.isRefreshingCatalog) {
                                CircularProgressIndicator(
                                    color = SoreviaAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Perbarui katalog Explore",
                                    tint = SoreviaTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Cari lagu, artis, album...",
                        isLoading = uiState.isSearchingRemote,
                        highContrast = hc,
                        onSubmit = { onSubmitSearch(uiState.searchQuery) }
                    )

                    if (trimmedQuery.length >= 2 && uiState.searchSuggestions.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = 18.dp, strong = true, highContrast = hc)
                                .padding(vertical = 4.dp)
                                .testTag("explore_suggestions_box")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SARAN PENCARIAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary
                                )
                                Text(
                                    text = "Tutup",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoreviaTextSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .glassClickable(onClick = onDismissSuggestions)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            uiState.searchSuggestions.forEachIndexed { idx, suggestion ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = SoreviaGlassBorder.copy(alpha = 0.25f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassClickable { onSubmitSearch(suggestion) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = SoreviaTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoreviaTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else if (trimmedQuery.length >= 2 &&
                        !uiState.remoteSearchQuery.equals(trimmedQuery, ignoreCase = true) &&
                        !uiState.isSearchingRemote
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                                .glassClickable { onSubmitSearch(trimmedQuery) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("explore_search_online_cta"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Cari \"$trimmedQuery\" di katalog SOREVIA",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (isSearchMode) {
            // =========================================================================
            // SEARCH RESULTS MODE (Filter: Semua, Lagu, Artis, Album)
            // =========================================================================
            item(key = "exp_search_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("explore_filter_row")
                ) {
                    items(ExploreFilter.entries) { filter ->
                        val selected = uiState.exploreFilter == filter
                        val count = when (filter) {
                            ExploreFilter.ALL -> searchSongs.size + searchArtists.size + searchAlbums.size
                            ExploreFilter.SONGS -> searchSongs.size
                            ExploreFilter.ARTISTS -> searchArtists.size
                            ExploreFilter.ALBUMS -> searchAlbums.size
                        }
                        val labelText = if (count > 0) "${filter.label} ($count)" else filter.label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (selected) Modifier.background(SoreviaAccent)
                                    else Modifier.liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                                )
                                .glassClickable { onSelectFilter(filter) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("explore_filter_${filter.name.lowercase()}")
                        ) {
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) SoreviaBlack else SoreviaTextSecondary
                            )
                        }
                    }
                }
            }

            if (uiState.isSearchingRemote) {
                item(key = "exp_searching_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 18.dp, strong = true, highContrast = hc)
                            .padding(14.dp)
                            .testTag("explore_searching_indicator"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Mencari \"${uiState.remoteSearchQuery.ifBlank { trimmedQuery }}\"...",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextPrimary
                        )
                    }
                }
            }

            if (!uiState.searchError.isNullOrBlank()) {
                item(key = "exp_search_error") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(cornerRadius = 18.dp, highContrast = hc)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = SoreviaTextPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = uiState.searchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onSubmitSearch(trimmedQuery) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("explore_search_retry")
                        ) {
                            Text("Coba Lagi", color = SoreviaAccent)
                        }
                    }
                }
            }

            val showArtists = (uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.ARTISTS) &&
                searchArtists.isNotEmpty()
            val showAlbums = (uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.ALBUMS) &&
                searchAlbums.isNotEmpty()
            val showSongs = (uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.SONGS) &&
                searchSongs.isNotEmpty()

            if (showArtists) {
                item(key = "exp_res_artists") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeSectionHeader(
                            title = "Artis Ditemukan",
                            badge = "${searchArtists.size}"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(searchArtists, key = { "search_art_${it.id}_${it.name}" }) { artist ->
                                ArtistCard(
                                    artist = artist,
                                    highContrast = hc,
                                    onPlayClick = { onOpenArtist(artist) },
                                    onToggleFollow = { onToggleFollowArtist(artist.name) }
                                )
                            }
                        }
                    }
                }
            }

            if (showAlbums) {
                item(key = "exp_res_albums") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeSectionHeader(
                            title = "Album Ditemukan",
                            badge = "${searchAlbums.size}"
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(searchAlbums, key = { "search_alb_${it.id}_${it.title}" }) { album ->
                                AlbumCard(
                                    album = album,
                                    highContrast = hc,
                                    onPlayClick = { onOpenAlbum(album) },
                                    onToggleSave = { onToggleSaveAlbum(album.title) }
                                )
                            }
                        }
                    }
                }
            }

            if (showSongs) {
                item(key = "exp_res_songs_header") {
                    HomeSectionHeader(
                        title = "Lagu Ditemukan",
                        badge = "${searchSongs.size}"
                    )
                }
                items(searchSongs, key = { "search_song_${it.id}" }) { song ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SongCard(
                            song = song,
                            isCurrentSong = currentSongId == song.id,
                            isPlaying = isPlaying,
                            highContrast = hc,
                            compact = compact,
                            isDownloaded = uiState.downloadedTracks.any { it.song.id == song.id },
                            downloadProgress = uiState.downloadProgressMap[song.id],
                            onPlayClick = { onPlaySong(song, searchSongs) },
                            onFavoriteClick = { onToggleFavorite(song.id) },
                            onAddToPlaylistClick = { onAddToPlaylist(song) },
                            onAddToQueueClick = { onAddToQueue(song) },
                            onPlayNextClick = { onPlayNext(song) },
                            onDownloadClick = { onDownloadSong(song) },
                            onDeleteDownloadClick = { onDeleteDownload(song.id) }
                        )
                    }
                }
            }

            val noMatchForActiveFilter = when (uiState.exploreFilter) {
                ExploreFilter.ALL -> !showArtists && !showAlbums && !showSongs
                ExploreFilter.SONGS -> !showSongs
                ExploreFilter.ARTISTS -> !showArtists
                ExploreFilter.ALBUMS -> !showAlbums
            }

            if (noMatchForActiveFilter && !uiState.isSearchingRemote) {
                item(key = "exp_res_empty") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Tidak ditemukan",
                            message = "Tidak ada hasil untuk \"$trimmedQuery\" pada kategori ${uiState.exploreFilter.label}.",
                            icon = Icons.Rounded.SearchOff,
                            actionLabel = if (trimmedQuery.length >= 2) "Cari Online" else "Reset Pencarian",
                            onActionClick = {
                                if (trimmedQuery.length >= 2) {
                                    onSubmitSearch(trimmedQuery)
                                } else {
                                    onSearchQueryChange("")
                                    onSelectCategory("Semua")
                                }
                            },
                            highContrast = hc
                        )
                    }
                }
            }
        } else {
            // =========================================================================
            // DISCOVERY MODE
            // =========================================================================

            // 1. Search History (newest on top, single delete, Hapus Semua with confirmation)
            if (uiState.searchHistory.isNotEmpty()) {
                item(key = "exp_disc_history") {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("explore_history_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Riwayat Pencarian",
                                style = MaterialTheme.typography.titleLarge,
                                color = SoreviaTextPrimary
                            )
                            TextButton(
                                onClick = { showClearHistoryConfirm = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_all_history_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = SoreviaTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus Semua", color = SoreviaTextSecondary)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.searchHistory.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                                        .padding(end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .glassClickable {
                                                onSearchQueryChange(item)
                                                onSubmitSearch(item)
                                            }
                                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                                            .testTag("history_chip_$item"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = SoreviaTextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoreviaTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveHistoryItem(item) },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("remove_history_$item")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus $item",
                                            tint = SoreviaTextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Trending Searches
            if (uiState.trendingSearches.isNotEmpty()) {
                item(key = "exp_disc_trending_searches") {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("explore_trending_searches_section"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Trending Searches",
                            style = MaterialTheme.typography.titleLarge,
                            color = SoreviaTextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.trendingSearches.forEach { trend ->
                                Row(
                                    modifier = Modifier
                                        .liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                                        .glassClickable {
                                            onSearchQueryChange(trend)
                                            onSubmitSearch(trend)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("trending_chip_$trend"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = SoreviaTextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = trend,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoreviaTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Popular Songs
            item(key = "exp_disc_popular_songs") {
                val trendingSec = uiState.trendingSection
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Lagu Populer",
                        subtitle = "Pilihan lagu paling banyak diputar dari katalog",
                        badge = "POPULER"
                    )
                    when {
                        (trendingSec.isLoading || uiState.isRefreshingCatalog) && popularSongs.isEmpty() -> {
                            HomeSectionSkeletonRow(highContrast = hc)
                        }
                        popularSongs.isEmpty() -> {
                            HomeSectionErrorCard(
                                message = trendingSec.errorMessage ?: "Belum ada lagu populer tersedia.",
                                highContrast = hc,
                                onRetry = { onRetrySection("trending") }
                            )
                        }
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(popularSongs, key = { "exp_pop_song_${it.id}" }) { song ->
                                    FeaturedSongCard(
                                        song = song,
                                        isCurrentSong = currentSongId == song.id,
                                        isPlaying = isPlaying,
                                        highContrast = hc,
                                        onClick = { onPlaySong(song, popularSongs) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Popular Artists
            item(key = "exp_disc_popular_artists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Artis Populer",
                        subtitle = "Musisi pilihan untuk dijelajahi diskografinya"
                    )
                    when {
                        uiState.isRefreshingCatalog && popularArtists.isEmpty() -> {
                            HomeSectionSkeletonRow(highContrast = hc)
                        }
                        popularArtists.isEmpty() -> {
                            HomeSectionErrorCard(
                                message = "Daftar artis populer akan muncul setelah katalog dimuat.",
                                highContrast = hc,
                                onRetry = onRefreshCatalog
                            )
                        }
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(popularArtists, key = { "exp_art_${it.id}_${it.name}" }) { artist ->
                                    ArtistCard(
                                        artist = artist,
                                        highContrast = hc,
                                        onPlayClick = { onOpenArtist(artist) },
                                        onToggleFollow = { onToggleFollowArtist(artist.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Popular Albums
            item(key = "exp_disc_popular_albums") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Album Populer",
                        subtitle = "Rilisan dan album lengkap siap diputar"
                    )
                    when {
                        uiState.isRefreshingCatalog && popularAlbums.isEmpty() -> {
                            HomeSectionSkeletonRow(highContrast = hc)
                        }
                        popularAlbums.isEmpty() -> {
                            HomeSectionErrorCard(
                                message = "Daftar album akan tampil setelah katalog termuat.",
                                highContrast = hc,
                                onRetry = onRefreshCatalog
                            )
                        }
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(popularAlbums, key = { "exp_alb_${it.id}_${it.title}" }) { album ->
                                    AlbumCard(
                                        album = album,
                                        highContrast = hc,
                                        onPlayClick = { onOpenAlbum(album) },
                                        onToggleSave = { onToggleSaveAlbum(album.title) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Indonesia Hits
            item(key = "exp_disc_indonesia_hits") {
                val sec = uiState.indonesiaHitsSection
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Indonesia Hits",
                        subtitle = "Lagu unggulan musisi tanah air",
                        badge = "ID HITS"
                    )
                    when {
                        sec.isLoading && sec.items.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                        sec.items.isEmpty() -> HomeSectionErrorCard(
                            message = sec.errorMessage ?: sec.emptyMessage ?: "Belum ada daftar Indonesia Hits.",
                            highContrast = hc,
                            onRetry = { onRetrySection("indonesia_hits") }
                        )
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(sec.items, key = { "exp_idhits_${it.id}" }) { song ->
                                    TaggedFeaturedSongCard(
                                        song = song,
                                        badge = "Hits ID",
                                        isCurrentSong = currentSongId == song.id,
                                        isPlaying = isPlaying,
                                        highContrast = hc,
                                        onClick = { onPlaySong(song, sec.items) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7. New Releases
            item(key = "exp_disc_new_releases") {
                val sec = uiState.newReleasesSection
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "New Releases",
                        subtitle = "Karya terbaru yang baru saja hadir"
                    )
                    when {
                        sec.isLoading && newReleaseSongs.isEmpty() -> HomeSectionSkeletonRow(highContrast = hc)
                        newReleaseSongs.isEmpty() -> HomeSectionErrorCard(
                            message = sec.errorMessage ?: sec.emptyMessage ?: "Belum ada rilis terbaru tersedia.",
                            highContrast = hc,
                            onRetry = { onRetrySection("new_releases") }
                        )
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(newReleaseSongs, key = { "exp_newrel_${it.id}" }) { song ->
                                    TaggedFeaturedSongCard(
                                        song = song,
                                        badge = "Rilis ${song.releaseYear}",
                                        isCurrentSong = currentSongId == song.id,
                                        isPlaying = isPlaying,
                                        highContrast = hc,
                                        onClick = { onPlaySong(song, newReleaseSongs) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8. Genre Musik
            item(key = "exp_disc_genres") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Genre Musik",
                        subtitle = "Pilih warna musik favoritmu (${uiState.genreCategories.size} genre)"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("explore_genres_row")
                    ) {
                        items(uiState.genreCategories, key = { "exp_genre_${it.id}" }) { genre ->
                            GenreCategoryCard(
                                genre = genre,
                                highContrast = hc,
                                onClick = { onOpenGenreDetail(genre) }
                            )
                        }
                    }
                }
            }

            // 9. Suasana / Mood
            item(key = "exp_disc_moods") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeSectionHeader(
                        title = "Suasana Musik",
                        subtitle = "Atmosfer lagu sesuai momen (${uiState.moodCategories.size} suasana)"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("explore_moods_row")
                    ) {
                        items(uiState.moodCategories, key = { "exp_mood_${it.id}" }) { mood ->
                            MoodCategoryCard(
                                mood = mood,
                                highContrast = hc,
                                onClick = { onOpenMoodDetail(mood) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = SoreviaSurfaceCard,
            titleContentColor = SoreviaTextPrimary,
            textContentColor = SoreviaTextSecondary,
            modifier = Modifier.testTag("clear_history_confirm_dialog"),
            title = {
                Text(
                    text = "Hapus Semua Riwayat?",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoreviaTextPrimary
                )
            },
            text = {
                Text(
                    text = "Seluruh riwayat pencarian yang tersimpan di perangkat dan akunmu akan dihapus secara permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoreviaTextSecondary
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearHistoryConfirm = false },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_clear_history_btn")
                ) {
                    Text("Batal", color = SoreviaTextPrimary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryConfirm = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoreviaAccent,
                        contentColor = SoreviaBlack
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_clear_history_btn")
                ) {
                    Text("Hapus Semua")
                }
            }
        )
    }
}
