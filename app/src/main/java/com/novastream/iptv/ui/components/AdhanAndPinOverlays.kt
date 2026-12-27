package com.novastream.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.novastream.iptv.data.prayer.PrayerTimesRepository
import com.novastream.iptv.ui.AdhanAlertState
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

/**
 * Fullscreen Adhan Overlay shown automatically when prayer time arrives.
 * Plays Makkah Adhan audio (if enabled) and stops whatever IPTV/YouTube stream was playing.
 */
@Composable
fun AdhanOverlayScreen(
    alert: AdhanAlertState,
    playAudio: Boolean,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    if (playAudio) {
        val adhanPlayer = remember(context) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(PrayerTimesRepository.ADHAN_AUDIO_URL))
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(adhanPlayer) {
            onDispose {
                adhanPlayer.stop()
                adhanPlayer.release()
            }
        }
    }

    val prayerDisplayName = if (strings.isArabic) alert.prayerName.arName else alert.prayerName.enName

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF061B17), Color(0xFF0A121D), Color(0xFF061512))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0E2420).copy(alpha = 0.92f))
                .border(2.dp, NovaColors.AccentGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(horizontal = 40.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(NovaColors.AccentGold.copy(alpha = 0.18f))
                    .border(2.dp, NovaColors.AccentGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = NovaColors.AccentGold,
                    modifier = Modifier.size(44.dp)
                )
            }

            Text(
                text = strings.adhanTimeNowTitle,
                color = NovaColors.AccentGold,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Text(
                text = prayerDisplayName,
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            if (alert.timeString.isNotBlank()) {
                Text(
                    text = alert.timeString,
                    color = NovaColors.AccentGreen,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = strings.adhanTimeNowSubtitle,
                color = NovaColors.TextSecondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NovaColors.AccentGold),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = strings.dismissAdhan,
                    color = Color(0xFF1F1300),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ParentalPinDialog(
    onVerify: (String) -> Boolean,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    val strings = LocalStrings.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaColors.SurfaceElevated,
        title = { Text(strings.enterPinTitle, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            pin = it
                            wrong = false
                        }
                    },
                    label = { Text(strings.parentalPin) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NovaColors.Primary,
                        unfocusedBorderColor = NovaColors.BorderSubtle,
                        focusedTextColor = NovaColors.TextPrimary,
                        unfocusedTextColor = NovaColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrong) {
                    Text(strings.wrongPin, color = NovaColors.AccentRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onVerify(pin)) {
                        onUnlocked()
                        onDismiss()
                    } else {
                        wrong = true
                        pin = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NovaColors.Primary)
            ) {
                Text("OK", color = Color(0xFF041421), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = NovaColors.TextSecondary)
            }
        }
    )
}
