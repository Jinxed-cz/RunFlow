package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.FavoriteRadioEntity
import com.example.radio.RadioPlaybackState
import com.example.radio.RadioStation
import com.example.ui.i18n.LocalAppStrings

private enum class RadioFilter(val id: String, val tag: String?) {
    FAVORITES("favorites", null),
    CZ_TOP("cz_top", null),
    ROCK("rock", "rock"),
    POP("pop", "pop"),
    DANCE("dance", "dance"),
    SPORT("sport", "sport"),
    NEWS("news", "news"),
    SEARCH("search", null),
}

@Composable
fun RadioPanel(
    skin: MediaSkinPalette,
    radioState: RadioPlaybackState,
    lastRadio: RadioStation?,
    favorites: List<FavoriteRadioEntity>,
    searchResults: List<RadioStation>,
    isSearching: Boolean,
    searchError: String?,
    bottomOverlayPadding: Dp = 0.dp,
    onSearch: (String) -> Unit,
    onLoadTopCzech: () -> Unit,
    onSearchByTag: (String) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onPlayCustomUrl: (String, String) -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    onOpenVisualizer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var activeFilter by remember { mutableStateOf(if (favorites.isNotEmpty()) RadioFilter.FAVORITES else RadioFilter.CZ_TOP) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddUrlDialog by remember { mutableStateOf(false) }

    val favoriteUuids = remember(favorites) { favorites.map { it.stationUuid }.toSet() }

    // Initial load of top Czech stations when opening Radio tab
    LaunchedEffect(Unit) {
        if (searchResults.isEmpty()) {
            onLoadTopCzech()
        }
    }

    if (showAddUrlDialog) {
        var nameInput by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddUrlDialog = false },
            containerColor = skin.dialogContainer,
            titleContentColor = skin.textPrimary,
            textContentColor = skin.textSecondary,
            title = { Text(strings.radioAddCustomTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(strings.radioStationNameHint) },
                        singleLine = true,
                        colors = mediaTextFieldColors(skin),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(strings.radioStreamUrlHint) },
                        singleLine = true,
                        colors = mediaTextFieldColors(skin),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = urlInput.trim()
                        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                            onPlayCustomUrl(nameInput.trim().ifBlank { "Online rádio" }, trimmed)
                            showAddUrlDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                ) { Text(strings.radioPlayBtn, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddUrlDialog = false }) {
                    Text(strings.cancel, color = skin.textSecondary)
                }
            },
        )
    }

    val displayedStations = remember(activeFilter, favorites, searchResults) {
        when (activeFilter) {
            RadioFilter.FAVORITES -> favorites.map {
                RadioStation(
                    uuid = it.stationUuid,
                    name = it.name,
                    streamUrl = it.streamUrl,
                    faviconUrl = it.faviconUrl,
                    country = it.country,
                    tags = it.tags,
                    bitrate = it.bitrate,
                    codec = it.codec,
                )
            }
            else -> searchResults
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(skin.background),
    ) {
        // Search & Filter Toolbar
        Surface(
            color = skin.topBar,
            border = BorderStroke(1.dp, skin.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.radioSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    activeFilter = RadioFilter.CZ_TOP
                                    onLoadTopCzech()
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.cancel, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (searchQuery.isNotBlank()) {
                                activeFilter = RadioFilter.SEARCH
                                onSearch(searchQuery)
                            }
                        }),
                        shape = RoundedCornerShape(12.dp),
                        colors = mediaTextFieldColors(skin),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("radio_search_input"),
                    )
                    Button(
                        onClick = {
                            if (searchQuery.isNotBlank()) {
                                activeFilter = RadioFilter.SEARCH
                                onSearch(searchQuery)
                            } else {
                                activeFilter = RadioFilter.CZ_TOP
                                onLoadTopCzech()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("radio_search_btn"),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = strings.radioSearchBtn, modifier = Modifier.size(20.dp))
                    }
                    OutlinedButton(
                        onClick = { showAddUrlDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, skin.border),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("radio_add_url_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = strings.radioAddCustomTitle, tint = skin.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("URL", color = skin.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                // Filter chips row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = listOf(
                        RadioFilter.FAVORITES to "${strings.radioFavoritesTab} (${favorites.size})",
                        RadioFilter.CZ_TOP to strings.radioCzTopTab,
                        RadioFilter.ROCK to "Rock",
                        RadioFilter.POP to "Pop",
                        RadioFilter.DANCE to "Dance",
                        RadioFilter.SPORT to "Sport",
                        RadioFilter.NEWS to strings.radioNewsTab,
                    )
                    items(chips) { (filter, label) ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activeFilter = filter
                                when {
                                    filter == RadioFilter.CZ_TOP -> onLoadTopCzech()
                                    filter.tag != null -> onSearchByTag(filter.tag)
                                }
                            },
                            colors = mediaFilterChipColors(skin),
                            border = mediaFilterChipBorder(skin, selected),
                            leadingIcon = if (filter == RadioFilter.FAVORITES) {
                                { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            } else null,
                            label = { Text(label, maxLines = 1, softWrap = false, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                        )
                    }
                }
            }
        }

        // Scrollable Radio Content
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 16.dp + bottomOverlayPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Active Now Playing Card
            radioState.station?.let { currentStation ->
                item(key = "now_playing") {
                    RadioNowPlayingCard(
                        skin = skin,
                        station = currentStation,
                        state = radioState,
                        isFavorite = favoriteUuids.contains(currentStation.uuid),
                        onTogglePause = onTogglePause,
                        onStop = onStop,
                        onToggleFavorite = { onToggleFavorite(currentStation) },
                        onVolumeChange = onVolumeChange,
                        onOpenVisualizer = onOpenVisualizer,
                    )
                }
            }

            // Last Played Station Card (shown when nothing is playing or a different station is remembered)
            if (lastRadio != null && lastRadio.streamUrl != radioState.station?.streamUrl) {
                item(key = "last_played") {
                    Surface(
                        color = skin.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, skin.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayStation(lastRadio) }
                            .testTag("radio_last_played_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StationAvatar(skin = skin, name = lastRadio.name, faviconUrl = lastRadio.faviconUrl, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, tint = skin.accent, modifier = Modifier.size(14.dp))
                                    Text(
                                        strings.radioLastPlayedLabel,
                                        color = skin.accent,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    lastRadio.name,
                                    color = skin.textPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(lastRadio) }) {
                                val fav = favoriteUuids.contains(lastRadio.uuid)
                                Icon(
                                    if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = strings.radioFavoritesTab,
                                    tint = if (fav) skin.coral else skin.iconMuted,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = skin.accent,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = strings.radioPlayBtn, tint = skin.onAccent)
                                }
                            }
                        }
                    }
                }
            }

            if (isSearching && activeFilter != RadioFilter.FAVORITES) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = skin.accent)
                    }
                }
            } else if (searchError != null && activeFilter != RadioFilter.FAVORITES) {
                item(key = "error") {
                    Surface(
                        color = skin.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, skin.coral.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(searchError, color = skin.coral, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = onLoadTopCzech,
                                border = BorderStroke(1.dp, skin.border),
                            ) {
                                Text(strings.reloadPlayerBtn, color = skin.textPrimary)
                            }
                        }
                    }
                }
            } else if (displayedStations.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        color = skin.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, skin.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Radio, contentDescription = null, tint = skin.accent, modifier = Modifier.size(34.dp))
                            Text(
                                text = if (activeFilter == RadioFilter.FAVORITES) strings.radioNoFavorites else strings.radioNoResults,
                                color = skin.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (activeFilter == RadioFilter.FAVORITES) {
                                TextButton(onClick = {
                                    activeFilter = RadioFilter.CZ_TOP
                                    onLoadTopCzech()
                                }) {
                                    Text(strings.radioBrowseTopBtn, color = skin.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(displayedStations, key = { "${activeFilter.id}_${it.uuid}_${it.streamUrl}" }) { station ->
                    val isCurrent = radioState.station?.streamUrl == station.streamUrl
                    val isFav = favoriteUuids.contains(station.uuid)
                    RadioStationRow(
                        skin = skin,
                        station = station,
                        isActive = isCurrent,
                        isPlaying = isCurrent && radioState.isPlaying,
                        isFavorite = isFav,
                        onPlay = {
                            if (isCurrent) onTogglePause() else onPlayStation(station)
                        },
                        onToggleFavorite = { onToggleFavorite(station) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioNowPlayingCard(
    skin: MediaSkinPalette,
    station: RadioStation,
    state: RadioPlaybackState,
    isFavorite: Boolean,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onToggleFavorite: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onOpenVisualizer: (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    Surface(
        color = skin.accentContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, skin.accent.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StationAvatar(skin = skin, name = station.name, faviconUrl = station.faviconUrl, size = 54.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = if (state.isPlaying) skin.emerald else if (state.isBuffering) skin.amber else skin.border,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = Color(0xFF071124),
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (state.isBuffering) "..." else if (state.isPlaying) "LIVE" else "PAUZA",
                                    color = Color(0xFF071124),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (station.bitrate > 0 || station.codec.isNotEmpty()) {
                            Text(
                                text = listOfNotNull(
                                    station.codec.ifBlank { null },
                                    if (station.bitrate > 0) "${station.bitrate}k" else null,
                                ).joinToString(" "),
                                color = skin.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    Text(
                        text = station.name,
                        color = skin.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = state.error ?: state.nowPlayingTitle.ifBlank { station.tags }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = if (state.error != null) skin.coral else skin.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = strings.radioFavoritesTab,
                        tint = if (isFavorite) skin.coral else skin.textPrimary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onTogglePause,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = skin.accent, contentColor = skin.onAccent),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = skin.onAccent, strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.isPlaying) strings.pause else strings.radioPlayBtn, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onStop,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, skin.border),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = skin.coral, modifier = Modifier.size(20.dp))
                }
                if (onOpenVisualizer != null) {
                    OutlinedButton(
                        onClick = onOpenVisualizer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, skin.accent.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("radio_open_visualizer_btn"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Vizualizér", tint = skin.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Efekty", color = skin.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = skin.textSecondary, modifier = Modifier.size(18.dp))
                Slider(
                    value = state.volumePct.toFloat(),
                    onValueChange = { onVolumeChange(it.toInt()) },
                    valueRange = 0f..150f,
                    colors = mediaSliderColors(skin),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${state.volumePct}%",
                    color = if (state.volumePct > 100) skin.amber else skin.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RadioStationRow(
    skin: MediaSkinPalette,
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Surface(
        color = if (isActive) skin.accentContainer.copy(alpha = 0.72f) else skin.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isActive) skin.accent else skin.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StationAvatar(skin = skin, name = station.name, faviconUrl = station.faviconUrl, size = 42.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    color = skin.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    station.country.ifBlank { null },
                    if (station.codec.isNotBlank() && station.bitrate > 0) "${station.codec} ${station.bitrate}k" else station.codec.ifBlank { null },
                    station.tags.ifBlank { null },
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = skin.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Oblíbené",
                    tint = if (isFavorite) skin.coral else skin.iconMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onPlay) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pauza" else "Přehrát",
                    tint = if (isActive) skin.accent else skin.textPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun StationAvatar(
    skin: MediaSkinPalette,
    name: String,
    faviconUrl: String,
    size: Dp,
) {
    val initials = remember(name) {
        name.split(" ", "-")
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "R" }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(skin.surfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = skin.accent,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.34f).sp,
        )
        if (faviconUrl.isNotBlank()) {
            AsyncImage(
                model = faviconUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
