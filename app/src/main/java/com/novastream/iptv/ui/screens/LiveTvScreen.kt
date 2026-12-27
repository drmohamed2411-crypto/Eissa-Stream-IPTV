package com.novastream.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.data.remote.XtreamLiveStream
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.components.FocusableChip
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

@Composable
fun LiveTvScreen(
    viewModel: MainViewModel,
    onRequestParentalPin: (onUnlocked: () -> Unit) -> Unit
) {
    val strings = LocalStrings.current
    val categories by viewModel.liveCategories.collectAsState()
    val streams by viewModel.liveStreams.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val epgCache by viewModel.epgCache.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val parentalUnlocked by viewModel.parentalUnlocked.collectAsState()

    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var focusedChannel by remember { mutableStateOf<XtreamLiveStream?>(null) }

    val favoriteIds = remember(favorites) {
        favorites.filter { it.contentType == ContentType.LIVE }.map { it.itemId }.toSet()
    }

    val filteredStreams = remember(streams, selectedCategoryId, searchQuery, settings, parentalUnlocked) {
        val catNamesById = categories.associate { it.categoryId to it.categoryName }
        streams.filter { stream ->
            val catId = stream.categoryId.orEmpty()
            val catName = catNamesById[catId].orEmpty()
            val isLocked = viewModel.isCategoryLocked(catId, catName)
            val matchesCat = selectedCategoryId == null || catId == selectedCategoryId
            val matchesQuery = searchQuery.isBlank() || stream.name.contains(searchQuery, ignoreCase = true)
            !isLocked && matchesCat && matchesQuery
        }
    }

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 720

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchPlaceholder, color = NovaColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NovaColors.Primary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NovaColors.Primary,
                unfocusedBorderColor = NovaColors.BorderSubtle,
                focusedContainerColor = NovaColors.SurfaceElevated,
                unfocusedContainerColor = NovaColors.Surface,
                focusedTextColor = NovaColors.TextPrimary,
                unfocusedTextColor = NovaColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // Category Chips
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
                        if (locked) {
                            onRequestParentalPin { selectedCategoryId = cat.categoryId }
                        } else {
                            selectedCategoryId = cat.categoryId
                        }
                    },
                    trailingIcon = if (locked) {
                        {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = strings.lockedCategory,
                                tint = NovaColors.AccentGold,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else null
                )
            }
        }

        // Main Content: Channel List + EPG Side Panel (on TV / Wide screens)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(if (isWideScreen) 0.58f else 1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (filteredStreams.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(strings.emptyList, color = NovaColors.TextSecondary)
                        }
                    }
                } else {
                    items(filteredStreams, key = { it.streamId }) { channel ->
                        val isFav = favoriteIds.contains(channel.streamId.toString())
                        val epgList = epgCache[channel.streamId].orEmpty()
                        val currentProgram = epgList.firstOrNull()

                        FocusableCard(
                            onClick = { viewModel.playLiveChannel(channel, filteredStreams) },
                            onFocused = {
                                focusedChannel = channel
                                viewModel.fetchEpgForChannel(channel.streamId)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NovaColors.Surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!channel.streamIcon.isNullOrBlank()) {
                                        AsyncImage(
                                            model = channel.streamIcon,
                                            contentDescription = channel.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.LiveTv,
                                            contentDescription = null,
                                            tint = NovaColors.Primary
                                        )
                                    }
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel.name,
                                        color = NovaColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (currentProgram != null) {
                                        Text(
                                            text = currentProgram.decodedTitle(),
                                            color = NovaColors.Primary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        viewModel.toggleFavorite(
                                            itemId = channel.streamId.toString(),
                                            contentType = ContentType.LIVE,
                                            name = channel.name,
                                            iconUrl = channel.streamIcon.orEmpty(),
                                            categoryId = channel.categoryId.orEmpty()
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (isFav) NovaColors.AccentRed else NovaColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isWideScreen) {
                val preview = focusedChannel ?: filteredStreams.firstOrNull()
                val epgList = preview?.let { epgCache[it.streamId] }.orEmpty()
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NovaColors.SurfaceElevated)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (preview != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!preview.streamIcon.isNullOrBlank()) {
                                AsyncImage(
                                    model = preview.streamIcon,
                                    contentDescription = preview.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NovaColors.Surface)
                                        .padding(6.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                text = preview.name,
                                color = NovaColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 2
                            )
                        }

                        if (epgList.isEmpty()) {
                            Text(strings.noEpg, color = NovaColors.TextSecondary, fontSize = 13.sp)
                        } else {
                            val now = epgList.first()
                            Text(strings.liveNow, color = NovaColors.AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(now.decodedTitle(), color = NovaColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            LinearProgressIndicator(
                                progress = { now.progressFraction() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = NovaColors.Primary,
                                trackColor = NovaColors.SurfaceHighlight
                            )
                            val desc = now.decodedDescription()
                            if (desc.isNotBlank()) {
                                Text(desc, color = NovaColors.TextSecondary, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                            if (epgList.size > 1) {
                                Spacer(Modifier.height(6.dp))
                                Text(strings.upNext, color = NovaColors.AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                epgList.drop(1).take(3).forEach { nextItem ->
                                    Text(
                                        text = "• ${nextItem.decodedTitle()}",
                                        color = NovaColors.TextSecondary,
                                        fontSize = 13.sp,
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
