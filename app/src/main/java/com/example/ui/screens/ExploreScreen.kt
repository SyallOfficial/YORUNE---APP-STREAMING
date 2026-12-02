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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.ExploreFilter
import com.example.data.model.Song
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.EmptyState
import com.example.ui.components.Header
import com.example.ui.components.SearchBar
import com.example.ui.components.SongCard
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaGlassStrong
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
    onSelectCategory: (String) -> Unit,
    onSelectFilter: (ExploreFilter) -> Unit,
    onRefreshCatalog: () -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {},
    onOpenAlbum: (Album) -> Unit = {},
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleSaveAlbum: (String) -> Unit,
    onToggleFollowArtist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hc = uiState.highContrastGlass
    val compact = uiState.compactLayout

    val categories = remember(uiState.allSongs) {
        val dynamicGenres = uiState.allSongs.map { it.genre }.distinct()
        val dynamicMoods = uiState.allSongs.map { it.mood }.distinct()
        (listOf("Semua") + dynamicGenres + dynamicMoods).distinct()
    }

    val query = uiState.searchQuery.trim().lowercase()
    val hasActiveRemoteResults = query.isNotEmpty() &&
        uiState.remoteSearchQuery.equals(uiState.searchQuery.trim(), ignoreCase = true) &&
        (uiState.remoteSearchSongs.isNotEmpty() ||
            uiState.remoteSearchArtists.isNotEmpty() ||
            uiState.remoteSearchAlbums.isNotEmpty())

    val filteredSongs = remember(
        uiState.allSongs,
        uiState.remoteSearchSongs,
        hasActiveRemoteResults,
        query,
        uiState.selectedCategory
    ) {
        val baseSongs = if (hasActiveRemoteResults) {
            (uiState.remoteSearchSongs + uiState.allSongs.filter {
                it.title.lowercase().contains(query) ||
                    it.artistName.lowercase().contains(query) ||
                    it.albumTitle.lowercase().contains(query)
            }).distinctBy { it.id }
        } else {
            uiState.allSongs.filter { song ->
                query.isEmpty() ||
                    song.title.lowercase().contains(query) ||
                    song.artistName.lowercase().contains(query) ||
                    song.albumTitle.lowercase().contains(query) ||
                    song.genre.lowercase().contains(query)
            }
        }
        if (uiState.selectedCategory == "Semua") {
            baseSongs
        } else {
            baseSongs.filter { song ->
                song.genre.equals(uiState.selectedCategory, ignoreCase = true) ||
                    song.mood.equals(uiState.selectedCategory, ignoreCase = true)
            }
        }
    }

    val filteredArtists = remember(uiState.artists, uiState.remoteSearchArtists, hasActiveRemoteResults, query) {
        if (hasActiveRemoteResults && uiState.remoteSearchArtists.isNotEmpty()) {
            uiState.remoteSearchArtists
        } else if (query.isEmpty()) {
            uiState.artists
        } else {
            uiState.artists.filter {
                it.name.lowercase().contains(query) || it.genre.lowercase().contains(query)
            }
        }
    }

    val filteredAlbums = remember(uiState.albums, uiState.remoteSearchAlbums, hasActiveRemoteResults, query) {
        if (hasActiveRemoteResults && uiState.remoteSearchAlbums.isNotEmpty()) {
            uiState.remoteSearchAlbums
        } else if (query.isEmpty()) {
            uiState.albums
        } else {
            uiState.albums.filter {
                it.title.lowercase().contains(query) || it.artistName.lowercase().contains(query)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Header(
                title = "Explore",
                subtitle = "MUSIK ONLINE & AUDIO LOKAL",
                showBrandMark = false,
                trailingContent = {
                    IconButton(
                        onClick = onRefreshCatalog,
                        enabled = !uiState.isRefreshingCatalog,
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(cornerRadius = 22.dp, highContrast = hc)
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
                                contentDescription = "Perbarui katalog",
                                tint = SoreviaTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Cari lagu, artis, atau album...",
                    highContrast = hc,
                    onSubmit = { onSubmitSearch(uiState.searchQuery) }
                )

                // Live Autocomplete Suggestions from endpoint=suggest
                if (uiState.searchQuery.trim().length >= 2 && uiState.searchSuggestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 16.dp, strong = true, highContrast = hc)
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
                                modifier = Modifier.glassClickable(onClick = onDismissSuggestions)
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
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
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
                } else if (uiState.searchQuery.trim().length >= 2 &&
                    !uiState.remoteSearchQuery.equals(uiState.searchQuery.trim(), ignoreCase = true)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                            .glassClickable { onSubmitSearch(uiState.searchQuery) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("explore_search_online_cta"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = SoreviaAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Cari \"${uiState.searchQuery.trim()}\" secara online",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Filter Chips (Semua, Lagu, Artis, Album)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ExploreFilter.entries) { filter ->
                    val selected = uiState.exploreFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (selected) Modifier.background(SoreviaAccent)
                                else Modifier.liquidGlass(cornerRadius = 14.dp, highContrast = hc)
                            )
                            .glassClickable { onSelectFilter(filter) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("explore_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) SoreviaBlack else SoreviaTextSecondary
                        )
                    }
                }
            }
        }

        if (uiState.isSearchingRemote) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(cornerRadius = 16.dp, highContrast = hc)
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
                        text = "Mencari \"${uiState.remoteSearchQuery}\"...",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoreviaTextPrimary
                    )
                }
            }
        }

        if (!uiState.searchError.isNullOrBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(cornerRadius = 16.dp, highContrast = hc)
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
                        onClick = { onSubmitSearch(uiState.searchQuery) },
                        modifier = Modifier.testTag("explore_search_retry")
                    ) {
                        Text("Coba Lagi", color = SoreviaAccent)
                    }
                }
            }
        }

        // Search History (when present)
        if (uiState.searchHistory.isNotEmpty() && query.isEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle("Riwayat Pencarian")
                        TextButton(onClick = onClearHistory) {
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
                                    .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                    .glassClickable {
                                        onSearchQueryChange(item)
                                        onSubmitSearch(item)
                                    }
                                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.History, null, tint = SoreviaTextSecondary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(item, style = MaterialTheme.typography.bodySmall, color = SoreviaTextPrimary)
                                IconButton(
                                    onClick = { onRemoveHistoryItem(item) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Hapus $item", tint = SoreviaTextSecondary, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trending Searches
        if (query.isEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionTitle("Pencarian Populer")
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.trendingSearches.forEach { trend ->
                            Row(
                                modifier = Modifier
                                    .liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                    .glassClickable {
                                        onSearchQueryChange(trend)
                                        onSubmitSearch(trend)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = SoreviaTextPrimary, modifier = Modifier.size(15.dp))
                                Text(trend, style = MaterialTheme.typography.bodySmall, color = SoreviaTextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Genre & Mood Categories
        item {
            Column {
                SectionTitle("Genre & Kategori", modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { category ->
                        val selected = uiState.selectedCategory == category
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (selected) Modifier.background(SoreviaGlassStrong)
                                    else Modifier.liquidGlass(cornerRadius = 12.dp, highContrast = hc)
                                )
                                .glassClickable { onSelectCategory(category) }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("category_chip_$category")
                        ) {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) SoreviaTextPrimary else SoreviaTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Popular Artists / Search Result Artists
        if ((uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.ARTISTS) && filteredArtists.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = if (hasActiveRemoteResults) "Artis Ditemukan (${filteredArtists.size})" else "Popular Artists",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredArtists, key = { "exp_art_${it.id}_${it.name}" }) { artist ->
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

        // Recommended Albums / Search Result Albums
        if ((uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.ALBUMS) && filteredAlbums.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = if (hasActiveRemoteResults) "Album Ditemukan (${filteredAlbums.size})" else "Recommended Albums",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredAlbums, key = { "exp_alb_${it.id}_${it.title}" }) { album ->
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

        // Song Results
        if (uiState.exploreFilter == ExploreFilter.ALL || uiState.exploreFilter == ExploreFilter.SONGS) {
            item {
                SectionTitle(
                    title = if (query.isEmpty()) "Katalog Lagu (${filteredSongs.size})" else "Hasil Lagu (${filteredSongs.size})",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            if (filteredSongs.isEmpty() && !uiState.isSearchingRemote) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyState(
                            title = "Tidak ditemukan",
                            message = if (query.isNotEmpty()) {
                                "Coba tekan Cari di keyboard untuk mencari secara online atau ubah filter."
                            } else {
                                "Coba kata kunci lain atau ubah filter kategori."
                            },
                            icon = Icons.Rounded.SearchOff,
                            actionLabel = if (query.length >= 2) "Cari Online" else "Reset Pencarian",
                            onActionClick = {
                                if (query.length >= 2) {
                                    onSubmitSearch(uiState.searchQuery)
                                } else {
                                    onSearchQueryChange("")
                                    onSelectCategory("Semua")
                                }
                            },
                            highContrast = hc
                        )
                    }
                }
            } else {
                items(filteredSongs, key = { "exp_${it.id}" }) { song ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SongCard(
                            song = song,
                            isCurrentSong = uiState.playerState.currentSong?.id == song.id,
                            isPlaying = uiState.playerState.isPlaying,
                            highContrast = hc,
                            compact = compact,
                            onPlayClick = {
                                onPlaySong(song, filteredSongs)
                            },
                            onFavoriteClick = { onToggleFavorite(song.id) },
                            onAddToPlaylistClick = { onAddToPlaylist(song) },
                            onAddToQueueClick = { onAddToQueue(song) },
                            onPlayNextClick = { onPlayNext(song) }
                        )
                    }
                }
            }
        }
    }
}
