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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.data.prayer.PrayerName
import com.novastream.iptv.data.prayer.PrayerSchedule
import com.novastream.iptv.ui.MainSection
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenAddAccount: () -> Unit
) {
    val strings = LocalStrings.current
    val activeAccount by viewModel.activeAccount.collectAsState()
    val liveCount = viewModel.liveStreams.collectAsState().value.size
    val vodCount = viewModel.vodStreams.collectAsState().value.size
    val seriesCount = viewModel.seriesList.collectAsState().value.size
    val favCount = viewModel.favorites.collectAsState().value.size
    val history by viewModel.watchHistory.collectAsState()
    val isLoading by viewModel.isLoadingContent.collectAsState()
    val error by viewModel.contentError.collectAsState()
    val prayerSchedule by viewModel.prayerSchedule.collectAsState()
    val settings by viewModel.settings.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header / Account Banner
        item {
            if (activeAccount == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF132238), Color(0xFF1B1F36))
                            )
                        )
                        .padding(24.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = strings.noAccountTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = NovaColors.TextPrimary
                        )
                        Text(
                            text = strings.noAccountSubtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = NovaColors.TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onOpenAddAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = NovaColors.Primary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF041421))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.addAccount, color = Color(0xFF041421), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val acc = activeAccount!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(NovaColors.SurfaceElevated, Color(0xFF16243A))
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(NovaColors.AccentGreen)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = acc.profileName,
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${strings.expiryDate}: ${acc.expDate}  •  ${strings.connections}: ${acc.activeCons}/${acc.maxConnections}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    FocusableCard(
                        onClick = { viewModel.refreshAllContent() },
                        containerColor = NovaColors.SurfaceHighlight
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NovaColors.Primary
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = NovaColors.Primary)
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(strings.refreshContent, color = NovaColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (error != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaColors.AccentRed.copy(alpha = 0.16f))
                        .padding(14.dp)
                ) {
                    Text(error!!, color = NovaColors.AccentRed, fontSize = 14.sp)
                }
            }
        }

        // Prayer Times Live Banner
        if (prayerSchedule != null && settings.adhanEnabled) {
            item {
                PrayerTimesCard(schedule = prayerSchedule!!)
            }
        }

        // Quick Access Tiles
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    QuickTile(
                        title = strings.navLive,
                        subtitle = "$liveCount",
                        icon = Icons.Default.LiveTv,
                        accent = NovaColors.Primary,
                        onClick = { viewModel.selectSection(MainSection.LIVE) }
                    )
                }
                item {
                    QuickTile(
                        title = strings.navMovies,
                        subtitle = "$vodCount",
                        icon = Icons.Default.Movie,
                        accent = NovaColors.AccentGold,
                        onClick = { viewModel.selectSection(MainSection.MOVIES) }
                    )
                }
                item {
                    QuickTile(
                        title = strings.navSeries,
                        subtitle = "$seriesCount",
                        icon = Icons.Default.Tv,
                        accent = Color(0xFFA855F7),
                        onClick = { viewModel.selectSection(MainSection.SERIES) }
                    )
                }
                item {
                    QuickTile(
                        title = strings.navYouTube,
                        subtitle = "HD / TV",
                        icon = Icons.Default.SmartDisplay,
                        accent = NovaColors.AccentRed,
                        onClick = { viewModel.selectSection(MainSection.YOUTUBE) }
                    )
                }
                item {
                    QuickTile(
                        title = strings.navFavorites,
                        subtitle = "$favCount",
                        icon = Icons.Default.Favorite,
                        accent = Color(0xFFEC4899),
                        onClick = { viewModel.selectSection(MainSection.FAVORITES) }
                    )
                }
            }
        }

        // Continue Watching Shelf
        if (history.isNotEmpty()) {
            item {
                Text(
                    text = strings.continueWatching,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(history, key = { "${it.contentType}_${it.itemId}" }) { item ->
                        FocusableCard(
                            onClick = { viewModel.resumeHistoryItem(item) },
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(118.dp)
                                        .background(NovaColors.Surface)
                                ) {
                                    if (item.posterUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = item.posterUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = NovaColors.Primary,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    if (item.contentType == ContentType.LIVE) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(NovaColors.AccentRed)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (item.contentType != ContentType.LIVE && item.durationMs > 0L) {
                                    LinearProgressIndicator(
                                        progress = { item.progressFraction() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp),
                                        color = NovaColors.Primary,
                                        trackColor = NovaColors.SurfaceHighlight
                                    )
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = item.title,
                                        color = NovaColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            color = NovaColors.TextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    FocusableCard(
        onClick = onClick,
        modifier = Modifier
            .width(168.dp)
            .height(112.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column {
                Text(title, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(subtitle, color = NovaColors.TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PrayerTimesCard(schedule: PrayerSchedule) {
    val strings = LocalStrings.current
    val next = schedule.nextPrayer()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0E2923), Color(0xFF122334))
                )
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = NovaColors.AccentGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${strings.prayerTimesTitle} (${schedule.city})",
                            color = NovaColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        if (schedule.dateLabel.isNotBlank()) {
                            Text(schedule.dateLabel, color = NovaColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
                if (next != null) {
                    val prayerLabel = if (strings.isArabic) next.first.arName else next.first.enName
                    val remaining = PrayerSchedule.formatCountdown(next.second, strings.isArabic)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(NovaColors.AccentGreen.copy(alpha = 0.2f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${strings.nextPrayerLabel}: $prayerLabel ($remaining)",
                            color = NovaColors.AccentGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(PrayerName.entries) { prayer ->
                    val isNext = next?.first == prayer
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isNext) NovaColors.AccentGreen.copy(alpha = 0.22f)
                                else NovaColors.Surface.copy(alpha = 0.7f)
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (strings.isArabic) prayer.arName else prayer.enName,
                                color = if (isNext) NovaColors.AccentGreen else NovaColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = schedule.times[prayer] ?: "--:--",
                                color = NovaColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
