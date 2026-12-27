package com.novastream.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novastream.iptv.data.local.AppLanguage
import com.novastream.iptv.data.local.AspectRatioMode
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableChip
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val strings = LocalStrings.current
    val settings by viewModel.settings.collectAsState()

    var pinDraft by remember(settings.parentalPin) { mutableStateOf(settings.parentalPin) }
    var cityDraft by remember(settings.prayerCity) { mutableStateOf(settings.prayerCity) }
    var countryDraft by remember(settings.prayerCountry) { mutableStateOf(settings.prayerCountry) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NovaColors.Primary,
        unfocusedBorderColor = NovaColors.BorderSubtle,
        focusedTextColor = NovaColors.TextPrimary,
        unfocusedTextColor = NovaColors.TextPrimary,
        focusedLabelColor = NovaColors.Primary,
        unfocusedLabelColor = NovaColors.TextSecondary
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(strings.navSettings, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        // Language & Player Preferences
        item {
            SettingsCard(title = strings.language) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusableChip(
                        label = "العربية (RTL)",
                        selected = settings.language == AppLanguage.ARABIC,
                        onClick = { viewModel.setLanguage(AppLanguage.ARABIC) }
                    )
                    FocusableChip(
                        label = "English (LTR)",
                        selected = settings.language == AppLanguage.ENGLISH,
                        onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(strings.liveFormat, color = NovaColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusableChip(
                        label = "HLS (.m3u8)",
                        selected = settings.liveStreamFormat == "m3u8",
                        onClick = { viewModel.setLiveStreamFormat("m3u8") }
                    )
                    FocusableChip(
                        label = "MPEG-TS (.ts)",
                        selected = settings.liveStreamFormat == "ts",
                        onClick = { viewModel.setLiveStreamFormat("ts") }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(strings.aspectRatio, color = NovaColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AspectRatioMode.entries.forEach { mode ->
                        FocusableChip(
                            label = mode.name,
                            selected = settings.defaultAspectRatio == mode,
                            onClick = { viewModel.setDefaultAspectRatio(mode) }
                        )
                    }
                }
            }
        }

        // Prayer Times & Auto-Adhan Section
        item {
            SettingsCard(title = strings.prayerTimesTitle) {
                SettingSwitchRow(
                    label = strings.adhanEnabledLabel,
                    checked = settings.adhanEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.updateAdhanSettings(
                            enabled = enabled,
                            closePlayer = settings.adhanClosePlayer,
                            playAudio = settings.adhanPlayAudio,
                            city = cityDraft,
                            country = countryDraft,
                            method = settings.prayerMethod
                        )
                    }
                )
                SettingSwitchRow(
                    label = strings.adhanClosePlayerLabel,
                    checked = settings.adhanClosePlayer,
                    onCheckedChange = { closePlayer ->
                        viewModel.updateAdhanSettings(
                            enabled = settings.adhanEnabled,
                            closePlayer = closePlayer,
                            playAudio = settings.adhanPlayAudio,
                            city = cityDraft,
                            country = countryDraft,
                            method = settings.prayerMethod
                        )
                    }
                )
                SettingSwitchRow(
                    label = strings.adhanPlayAudioLabel,
                    checked = settings.adhanPlayAudio,
                    onCheckedChange = { playAudio ->
                        viewModel.updateAdhanSettings(
                            enabled = settings.adhanEnabled,
                            closePlayer = settings.adhanClosePlayer,
                            playAudio = playAudio,
                            city = cityDraft,
                            country = countryDraft,
                            method = settings.prayerMethod
                        )
                    }
                )

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = cityDraft,
                        onValueChange = { cityDraft = it },
                        label = { Text(strings.cityLabel) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = countryDraft,
                        onValueChange = { countryDraft = it },
                        label = { Text(strings.countryLabel) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            viewModel.updateAdhanSettings(
                                enabled = settings.adhanEnabled,
                                closePlayer = settings.adhanClosePlayer,
                                playAudio = settings.adhanPlayAudio,
                                city = cityDraft,
                                country = countryDraft,
                                method = settings.prayerMethod
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaColors.Primary)
                    ) {
                        Text(strings.save, color = Color(0xFF041421), fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(onClick = { viewModel.triggerTestAdhan() }) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = NovaColors.AccentGreen)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.testAdhanNow, color = NovaColors.AccentGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Parental Control Section
        item {
            SettingsCard(title = strings.parentalControl) {
                Text(strings.lockCategoriesHint, color = NovaColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    label = strings.enableParental,
                    checked = settings.parentalEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.setParentalControl(enabled, pinDraft.take(4).ifBlank { "0000" })
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinDraft = it },
                        label = { Text(strings.parentalPin) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = fieldColors,
                        modifier = Modifier.width(180.dp)
                    )
                    Button(
                        enabled = pinDraft.length == 4,
                        onClick = { viewModel.setParentalControl(settings.parentalEnabled, pinDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaColors.AccentGold)
                    ) {
                        Text(strings.save, color = Color(0xFF1F1300), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NovaColors.SurfaceElevated)
            .padding(18.dp)
    ) {
        Text(title, color = NovaColors.Primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = NovaColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF041421),
                checkedTrackColor = NovaColors.Primary
            )
        )
    }
}
