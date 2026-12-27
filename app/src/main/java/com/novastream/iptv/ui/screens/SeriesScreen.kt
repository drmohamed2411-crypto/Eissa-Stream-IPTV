package com.novastream.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.data.remote.XtreamSeries
import com.novastream.iptv.data.remote.XtreamSeriesInfoResponse
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.components.FocusableChip
import com.novastream.iptv.ui.components.TvFriendlySearchBar
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SeriesScreen(
    viewModel: MainViewModel,
    onRequestParentalPin: (onUnlocked: () -> Unit) -> Unit
) {
    val selectedSeries by viewModel.selectedSeries.collectAsState()
    val selectedSeriesInfo by viewModel.selectedSeriesInfo.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()

    if (selectedSeries != null) {
        SeriesDetailView(
            series = selectedSeries!!,
            info = selectedSeriesInfo,
            watchHistory = watchHistory,
            isFavorite = viewModel.isFavorite(selectedSeries!!.seriesId.toString(), ContentType.SERIES),
            onBack = { viewModel.closeSeriesDetails() },
            onToggleFavorite = {
                viewModel.toggleFavorite(
                    itemId = selectedSeries!!.seriesId.toString(),
                    contentType = ContentType.SERIES,
                    name = selectedSeries!!.name,
                    iconUrl = selectedSeries!!.cover.orEmpty(),
                    categoryId = selectedSeries!!.categoryId.orEmpty()
                )
            },
            onPlayEpisode = { seasonNum, ep ->
                viewModel.playEpisode(
                    series = selectedSeries!!,
                    seasonNumber = seasonNum,
                    episodeId = ep.id,
                    episodeNum = ep.episodeNum,
                    episodeTitle = ep.title,
                    extension = ep.containerExtension,
                    poster = ep.info?.movieImage ?: selectedSeries!!.cover
                )
            }
        )
        return
    }

    val strings = LocalStrings.current
    val context = LocalContext.current
    val categories by viewModel.seriesCategories.collectAsState()
    val seriesList by viewModel.seriesList.collectAsState()
    val byCategory by viewModel.seriesByCategory.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val parentalUnlocked by viewModel.parentalUnlocked.collectAsState()

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered by produceState(
        initialValue = emptyList<XtreamSeries>(),
        key1 = seriesList,
        key2 = selectedCategoryId,
        key3 = Triple(searchQuery, settings.parentalEnabled, parentalUnlocked)
    ) {
        if (searchQuery.isNotBlank()) delay(180L)
        value = withContext(Dispatchers.Default) {
            val baseList = if (selectedCategoryId == null) seriesList else byCategory[selectedCategoryId].orEmpty()
            val catNamesById = categories.associate { it.categoryId to it.categoryName }
            val q = searchQuery.trim()
            baseList.filter { item ->
                val catId = item.categoryId.orEmpty()
                val catName = catNamesById[catId].orEmpty()
                val locked = viewModel.isCategoryLocked(catId, catName)
                val matchQuery = q.isEmpty() || item.name.contains(q, ignoreCase = true)
                !locked && matchQuery
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FocusableChip(
                    label = "${strings.allCategories} (${seriesList.size})",
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null }
                )
            }
            items(categories, key = { it.categoryId }) { cat ->
                val locked = viewModel.isCategoryLocked(cat.categoryId, cat.categoryName)
                FocusableChip(
                    label = cat.categoryName,
                    selected = selectedCategoryId == cat.categoryId,
                    onClick = {
                        if (locked) onRequestParentalPin { selectedCategoryId = cat.categoryId }
                        else selectedCategoryId = cat.categoryId
                    },
                    trailingIcon = if (locked) {
                        { Icon(Icons.Default.Lock, contentDescription = null, tint = NovaColors.AccentGold, modifier = Modifier.size(14.dp)) }
                    } else null
                )
            }
        }

        TvFriendlySearchBar(
            query = searchQuery,
            placeholder = strings.searchPlaceholder,
            onQueryChange = { searchQuery = it }
        )

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.emptyList, color = NovaColors.TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.seriesId }) { item ->
                    FocusableCard(onClick = { viewModel.openSeriesDetails(item) }) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.68f)
                                    .background(NovaColors.Surface)
                            ) {
                                if (!item.cover.isNullOrBlank()) {
                                    AsyncImage(
                                        model = remember(item.cover) {
                                            ImageRequest.Builder(context)
                                                .data(item.cover)
                                                .size(240, 360)
                                                .build()
                                        },
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Tv,
                                        contentDescription = null,
                                        tint = NovaColors.TextSecondary,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                                if (!item.rating.isNullOrBlank() && item.rating != "0") {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("★ ${item.rating}", color = NovaColors.AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                text = item.name,
                                color = NovaColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesDetailView(
    series: XtreamSeries,
    info: XtreamSeriesInfoResponse?,
    watchHistory: List<com.novastream.iptv.data.local.WatchHistoryEntity>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayEpisode: (seasonNum: Int, ep: com.novastream.iptv.data.remote.XtreamEpisode) -> Unit
) {
    val strings = LocalStrings.current
    val seasonsMap = remember(info) { info?.parsedEpisodesBySeason().orEmpty() }
    val seasonNumbers = remember(seasonsMap) { seasonsMap.keys.toList() }
    var selectedSeason by remember(seasonNumbers) { mutableStateOf(seasonNumbers.firstOrNull() ?: 1) }
    val historyByEpisodeId = remember(watchHistory) {
        watchHistory.filter { it.contentType == ContentType.SERIES }.associateBy { it.itemId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = NovaColors.TextPrimary)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(
                    modifier = Modifier
                        .width(130.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaColors.SurfaceElevated)
                ) {
                    if (!series.cover.isNullOrBlank()) {
                        AsyncImage(
                            model = series.cover,
                            contentDescription = series.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(series.name, color = NovaColors.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    if (!series.genre.isNullOrBlank()) {
                        Text(series.genre, color = NovaColors.Primary, fontSize = 13.sp)
                    }
                    if (!series.plot.isNullOrBlank()) {
                        Text(series.plot, color = NovaColors.TextSecondary, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) NovaColors.AccentRed else NovaColors.TextPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFavorite) strings.removeFavorite else strings.addFavorite, color = NovaColors.TextPrimary)
                    }
                }
            }
        }

        if (info == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NovaColors.Primary)
                }
            }
        } else {
            item {
                Text(strings.seasons, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasonNumbers) { sNum ->
                        FocusableChip(
                            label = "${strings.season} $sNum",
                            selected = selectedSeason == sNum,
                            onClick = { selectedSeason = sNum }
                        )
                    }
                }
            }

            val episodes = seasonsMap[selectedSeason].orEmpty()
            items(episodes, key = { it.id }) { ep ->
                val epHistory = historyByEpisodeId[ep.id]
                val canResume = epHistory != null && epHistory.positionMs > 2000L && epHistory.progressFraction() < 0.95f
                FocusableCard(
                    onClick = { onPlayEpisode(selectedSeason, ep) },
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
                                .width(100.dp)
                                .height(60.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(NovaColors.Surface),
                            contentAlignment = Alignment.Center
                        ) {
                            val img = ep.info?.movieImage ?: series.cover
                            if (!img.isNullOrBlank()) {
                                AsyncImage(
                                    model = img,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                            if (canResume && epHistory != null && epHistory.durationMs > 0L) {
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { epHistory.progressFraction() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .align(Alignment.BottomCenter),
                                    color = NovaColors.AccentGreen,
                                    trackColor = Color.Black.copy(alpha = 0.6f)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.episode} ${ep.episodeNum}: ${ep.title}",
                                color = NovaColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (canResume && epHistory != null) {
                                Text(
                                    text = "${strings.resumeFrom} ${formatEpResumeTime(epHistory.positionMs)}",
                                    color = NovaColors.AccentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (!ep.info?.duration.isNullOrBlank()) {
                                Text(ep.info!!.duration!!, color = NovaColors.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatEpResumeTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
