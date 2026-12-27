package com.novastream.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.ui.MainSection
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.components.FocusableChip
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

@Composable
fun FavoritesScreen(viewModel: MainViewModel) {
    val strings = LocalStrings.current
    val favorites by viewModel.favorites.collectAsState()
    val liveStreams by viewModel.liveStreams.collectAsState()
    val vodStreams by viewModel.vodStreams.collectAsState()
    val seriesList by viewModel.seriesList.collectAsState()

    var filterType by remember { mutableStateOf<String?>(null) }

    val filtered = remember(favorites, filterType) {
        if (filterType == null) favorites else favorites.filter { it.contentType == filterType }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.navFavorites, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FocusableChip(strings.allCategories, filterType == null, onClick = { filterType = null })
            }
            item {
                FocusableChip(strings.navLive, filterType == ContentType.LIVE, onClick = { filterType = ContentType.LIVE })
            }
            item {
                FocusableChip(strings.navMovies, filterType == ContentType.VOD, onClick = { filterType = ContentType.VOD })
            }
            item {
                FocusableChip(strings.navSeries, filterType == ContentType.SERIES, onClick = { filterType = ContentType.SERIES })
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.emptyList, color = NovaColors.TextSecondary)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filtered, key = { "${it.contentType}_${it.itemId}" }) { fav ->
                    FocusableCard(
                        onClick = {
                            when (fav.contentType) {
                                ContentType.LIVE -> {
                                    val ch = liveStreams.firstOrNull { it.streamId.toString() == fav.itemId }
                                    if (ch != null) viewModel.playLiveChannel(ch, liveStreams)
                                }
                                ContentType.VOD -> {
                                    val vod = vodStreams.firstOrNull { it.streamId.toString() == fav.itemId }
                                    if (vod != null) {
                                        viewModel.selectSection(MainSection.MOVIES)
                                        viewModel.openVodDetails(vod)
                                    }
                                }
                                ContentType.SERIES -> {
                                    val ser = seriesList.firstOrNull { it.seriesId.toString() == fav.itemId }
                                    if (ser != null) {
                                        viewModel.selectSection(MainSection.SERIES)
                                        viewModel.openSeriesDetails(ser)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NovaColors.Surface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (fav.iconUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = fav.iconUrl,
                                        contentDescription = fav.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val ic = when (fav.contentType) {
                                        ContentType.LIVE -> Icons.Default.LiveTv
                                        ContentType.VOD -> Icons.Default.Movie
                                        else -> Icons.Default.Tv
                                    }
                                    Icon(ic, contentDescription = null, tint = NovaColors.Primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fav.name, color = NovaColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(fav.contentType, color = NovaColors.Primary, fontSize = 11.sp)
                            }
                            IconButton(
                                onClick = {
                                    viewModel.toggleFavorite(
                                        itemId = fav.itemId,
                                        contentType = fav.contentType,
                                        name = fav.name,
                                        iconUrl = fav.iconUrl
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = NovaColors.AccentRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
