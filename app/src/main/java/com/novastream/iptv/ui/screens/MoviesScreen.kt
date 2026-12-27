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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.novastream.iptv.data.remote.XtreamVodInfoResponse
import com.novastream.iptv.data.remote.XtreamVodStream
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
fun MoviesScreen(
    viewModel: MainViewModel,
    onRequestParentalPin: (onUnlocked: () -> Unit) -> Unit
) {
    val selectedVod by viewModel.selectedVod.collectAsState()
    val selectedVodInfo by viewModel.selectedVodInfo.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()

    if (selectedVod != null) {
        val savedHistory = remember(watchHistory, selectedVod) {
            watchHistory.firstOrNull {
                it.contentType == ContentType.VOD && it.itemId == selectedVod!!.streamId.toString()
            }
        }
        MovieDetailView(
            vod = selectedVod!!,
            info = selectedVodInfo,
            savedHistory = savedHistory,
            isFavorite = viewModel.isFavorite(selectedVod!!.streamId.toString(), ContentType.VOD),
            onBack = { viewModel.closeVodDetails() },
            onPlay = { startOver -> viewModel.playVod(selectedVod!!, startFromBeginning = startOver) },
            onToggleFavorite = {
                viewModel.toggleFavorite(
                    itemId = selectedVod!!.streamId.toString(),
                    contentType = ContentType.VOD,
                    name = selectedVod!!.name,
                    iconUrl = selectedVod!!.streamIcon.orEmpty(),
                    categoryId = selectedVod!!.categoryId.orEmpty(),
                    extraExtension = selectedVod!!.containerExtension.orEmpty()
                )
            }
        )
        return
    }

    val strings = LocalStrings.current
    val context = LocalContext.current
    val categories by viewModel.vodCategories.collectAsState()
    val streams by viewModel.vodStreams.collectAsState()
    val byCategory by viewModel.vodByCategory.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val parentalUnlocked by viewModel.parentalUnlocked.collectAsState()

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered by produceState(
        initialValue = emptyList<XtreamVodStream>(),
        key1 = streams,
        key2 = selectedCategoryId,
        key3 = Triple(searchQuery, settings.parentalEnabled, parentalUnlocked)
    ) {
        if (searchQuery.isNotBlank()) delay(180L)
        value = withContext(Dispatchers.Default) {
            val baseList = if (selectedCategoryId == null) streams else byCategory[selectedCategoryId].orEmpty()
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
                    label = "${strings.allCategories} (${streams.size})",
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
                items(filtered, key = { it.streamId }) { vod ->
                    FocusableCard(onClick = { viewModel.openVodDetails(vod) }) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.68f)
                                    .background(NovaColors.Surface)
                            ) {
                                if (!vod.streamIcon.isNullOrBlank()) {
                                    AsyncImage(
                                        model = remember(vod.streamIcon) {
                                            ImageRequest.Builder(context)
                                                .data(vod.streamIcon)
                                                .size(240, 360)
                                                .build()
                                        },
                                        contentDescription = vod.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Movie,
                                        contentDescription = null,
                                        tint = NovaColors.TextSecondary,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                                if (!vod.rating.isNullOrBlank() && vod.rating != "0") {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("★ ${vod.rating}", color = NovaColors.AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                text = vod.name,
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
private fun MovieDetailView(
    vod: XtreamVodStream,
    info: XtreamVodInfoResponse?,
    savedHistory: com.novastream.iptv.data.local.WatchHistoryEntity?,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onPlay: (startFromBeginning: Boolean) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val strings = LocalStrings.current
    val vodInfo = info?.info
    val backdrop = vodInfo?.firstBackdrop() ?: vod.streamIcon
    val canResume = savedHistory != null && savedHistory.positionMs > 2000L && savedHistory.progressFraction() < 0.95f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = NovaColors.TextPrimary)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(160.dp)
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NovaColors.SurfaceElevated)
            ) {
                if (!backdrop.isNullOrBlank()) {
                    AsyncImage(
                        model = vod.streamIcon ?: backdrop,
                        contentDescription = vod.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (canResume && savedHistory != null && savedHistory.durationMs > 0L) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { savedHistory.progressFraction() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .align(Alignment.BottomCenter),
                        color = NovaColors.Primary,
                        trackColor = Color.Black.copy(alpha = 0.6f)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(vod.name, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                val metaParts = listOfNotNull(
                    vodInfo?.releaseDate?.takeIf { it.isNotBlank() },
                    vodInfo?.duration?.takeIf { it.isNotBlank() },
                    vodInfo?.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" }
                        ?: vod.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" }
                )
                if (metaParts.isNotEmpty()) {
                    Text(metaParts.joinToString("  •  "), color = NovaColors.AccentGold, fontSize = 14.sp)
                }
                if (!vodInfo?.genre.isNullOrBlank()) {
                    Text("${strings.genre}: ${vodInfo!!.genre}", color = NovaColors.TextSecondary, fontSize = 13.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onPlay(false) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canResume) NovaColors.AccentGreen else NovaColors.Primary
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF041421))
                        Spacer(Modifier.width(6.dp))
                        val btnText = if (canResume && savedHistory != null) {
                            "${strings.resumeFrom} ${formatResumeTime(savedHistory.positionMs)}"
                        } else {
                            strings.playNow
                        }
                        Text(btnText, color = Color(0xFF041421), fontWeight = FontWeight.Bold)
                    }
                    if (canResume) {
                        OutlinedButton(onClick = { onPlay(true) }) {
                            Text(
                                text = if (strings.isArabic) "من البداية" else "Start Over",
                                color = NovaColors.TextPrimary
                            )
                        }
                    }
                    OutlinedButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) NovaColors.AccentRed else NovaColors.TextPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isFavorite) strings.removeFavorite else strings.addFavorite,
                            color = NovaColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (!vodInfo?.plot.isNullOrBlank()) {
            Text(strings.plot, color = NovaColors.Primary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(vodInfo!!.plot!!, color = NovaColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        if (!vodInfo?.cast.isNullOrBlank()) {
            Text("${strings.cast}: ${vodInfo!!.cast}", color = NovaColors.TextSecondary, fontSize = 13.sp)
        }
        if (!vodInfo?.director.isNullOrBlank()) {
            Text("${strings.director}: ${vodInfo!!.director}", color = NovaColors.TextSecondary, fontSize = 13.sp)
        }
    }
}

private fun formatResumeTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
