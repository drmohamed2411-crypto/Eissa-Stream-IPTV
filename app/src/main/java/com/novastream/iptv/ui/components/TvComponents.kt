package com.novastream.iptv.ui.components

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.scale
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
 * TV & Touch friendly interactive card with crisp D-Pad focus ring and subtle zoom animation.
 */
@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = NovaColors.SurfaceElevated,
    focusedContainerColor: Color = NovaColors.SurfaceHighlight,
    selected: Boolean = false,
    borderWidth: Dp = 2.dp,
    onFocused: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        label = "tvCardScale"
    )
    val borderColor = when {
        isFocused -> NovaColors.Primary
        selected -> NovaColors.AccentGold
        else -> NovaColors.BorderSubtle
    }
    val bgColor = if (isFocused) focusedContainerColor else containerColor

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (isFocused || selected) borderWidth else 1.dp,
                color = borderColor,
                shape = shape
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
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
        selected -> NovaColors.Primary.copy(alpha = 0.22f)
        isFocused -> NovaColors.SurfaceHighlight
        else -> NovaColors.SurfaceElevated
    }
    val border = when {
        isFocused -> NovaColors.Primary
        selected -> NovaColors.AccentGold
        else -> NovaColors.BorderSubtle
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isFocused || selected) 1.8.dp else 1.dp, border),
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
