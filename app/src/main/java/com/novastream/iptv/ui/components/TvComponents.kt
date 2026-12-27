package com.novastream.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novastream.iptv.ui.theme.NovaColors

/**
 * Zero-jank TV & Touch interactive card with crisp D-Pad focus ring (no heavy scale animation
 * during rapid TV remote scrolling).
 */
@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = NovaColors.SurfaceElevated,
    focusedContainerColor: Color = NovaColors.SurfaceHighlight,
    selected: Boolean = false,
    borderWidth: Dp = 2.5.dp,
    onFocused: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = when {
        isFocused -> NovaColors.AccentGold
        selected -> NovaColors.Primary
        else -> NovaColors.BorderSubtle
    }
    val bgColor = if (isFocused) focusedContainerColor else containerColor

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (isFocused || selected) borderWidth else 1.dp,
                color = borderColor,
                shape = shape
            )
            .onFocusChanged {
                if (isFocused != it.isFocused) {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused?.invoke()
                }
            }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        content(isFocused)
    }
}

@Composable
fun FocusableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val bg = when {
        isFocused -> NovaColors.AccentGold.copy(alpha = 0.24f)
        selected -> NovaColors.Primary.copy(alpha = 0.22f)
        else -> NovaColors.SurfaceElevated
    }
    val border = when {
        isFocused -> NovaColors.AccentGold
        selected -> NovaColors.Primary
        else -> NovaColors.BorderSubtle
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isFocused || selected) 2.dp else 1.dp, border),
        modifier = modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(PaddingValues(horizontal = 14.dp, vertical = 9.dp))
        ) {
            Text(
                text = label,
                color = if (selected || isFocused) NovaColors.TextPrimary else NovaColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(6.dp))
                trailingIcon()
            }
        }
    }
}

/**
 * TV-friendly collapsible Search Bar: starts as a clean button so D-Pad focus never
 * accidentally pops up the Android TV keyboard while browsing categories or channels.
 */
@Composable
fun TvFriendlySearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(query.isNotBlank()) }

    if (!expanded && query.isBlank()) {
        FocusableCard(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            containerColor = NovaColors.Surface,
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = NovaColors.Primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(placeholder, color = NovaColors.TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    } else {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder, color = NovaColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NovaColors.Primary) },
            trailingIcon = {
                IconButton(onClick = {
                    onQueryChange("")
                    expanded = false
                }) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = NovaColors.TextSecondary)
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NovaColors.Primary,
                unfocusedBorderColor = NovaColors.BorderSubtle,
                focusedContainerColor = NovaColors.SurfaceElevated,
                unfocusedContainerColor = NovaColors.Surface,
                focusedTextColor = NovaColors.TextPrimary,
                unfocusedTextColor = NovaColors.TextPrimary
            ),
            modifier = modifier.fillMaxWidth()
        )
    }
}
