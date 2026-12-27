package com.novastream.iptv

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novastream.iptv.data.local.AppLanguage
import com.novastream.iptv.ui.MainSection
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.AdhanOverlayScreen
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.components.ParentalPinDialog
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.i18n.stringsFor
import com.novastream.iptv.ui.player.ProMediaPlayerScreen
import com.novastream.iptv.ui.screens.AccountsScreen
import com.novastream.iptv.ui.screens.AddXtreamAccountDialog
import com.novastream.iptv.ui.screens.FavoritesScreen
import com.novastream.iptv.ui.screens.HomeScreen
import com.novastream.iptv.ui.screens.LiveTvScreen
import com.novastream.iptv.ui.screens.MoviesScreen
import com.novastream.iptv.ui.screens.SeriesScreen
import com.novastream.iptv.ui.screens.SettingsScreen
import com.novastream.iptv.ui.screens.YouTubeScreen
import com.novastream.iptv.ui.theme.NovaColors
import com.novastream.iptv.ui.theme.NovaStreamTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val isInPipState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NovaStreamTheme {
                NovaStreamRootApp(
                    viewModel = viewModel,
                    isInPipMode = isInPipState.value
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && viewModel.activePlayback.value != null) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState.value = isInPictureInPictureMode
    }
}

private data class NavItem(
    val section: MainSection,
    val label: String,
    val icon: ImageVector
)

@Composable
private fun NovaStreamRootApp(
    viewModel: MainViewModel,
    isInPipMode: Boolean
) {
    val settings by viewModel.settings.collectAsState()
    val selectedSection by viewModel.selectedSection.collectAsState()
    val selectedVod by viewModel.selectedVod.collectAsState()
    val selectedSeries by viewModel.selectedSeries.collectAsState()
    val activePlayback by viewModel.activePlayback.collectAsState()
    val activeAdhan by viewModel.activeAdhanAlert.collectAsState()

    val strings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDirection = if (settings.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = LocalContext.current

    var showAddAccountDialog by remember { mutableStateOf(false) }
    var pendingPinCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    // Global Back button handler for Android phone & Android TV Remote
    BackHandler(enabled = true) {
        when {
            activeAdhan != null -> viewModel.dismissAdhanAlert()
            showAddAccountDialog -> showAddAccountDialog = false
            pendingPinCallback != null -> pendingPinCallback = null
            activePlayback != null -> viewModel.closePlayer()
            selectedVod != null -> viewModel.closeVodDetails()
            selectedSeries != null -> viewModel.closeSeriesDetails()
            selectedSection != MainSection.HOME -> viewModel.selectSection(MainSection.HOME)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    (context as? ComponentActivity)?.finish()
                } else {
                    lastBackPressTime = now
                    val msg = if (strings.isArabic) "اضغط رجوع مرة أخرى للخروج" else "Press Back again to exit"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val config = LocalConfiguration.current
    val useSideRail = config.screenWidthDp >= 720 ||
        (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

    val navItems = remember(strings) {
        listOf(
            NavItem(MainSection.HOME, strings.navHome, Icons.Default.Home),
            NavItem(MainSection.LIVE, strings.navLive, Icons.Default.LiveTv),
            NavItem(MainSection.MOVIES, strings.navMovies, Icons.Default.Movie),
            NavItem(MainSection.SERIES, strings.navSeries, Icons.Default.Tv),
            NavItem(MainSection.YOUTUBE, strings.navYouTube, Icons.Default.SmartDisplay),
            NavItem(MainSection.FAVORITES, strings.navFavorites, Icons.Default.Favorite),
            NavItem(MainSection.ACCOUNTS, strings.navAccounts, Icons.Default.AccountCircle),
            NavItem(MainSection.SETTINGS, strings.navSettings, Icons.Default.Settings)
        )
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NovaColors.Background)
        ) {
            // Main App Content (Adaptive TV Side Rail vs Mobile Bottom Bar)
            if (useSideRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // TV / Tablet Sidebar Rail
                    Column(
                        modifier = Modifier
                            .width(210.dp)
                            .fillMaxHeight()
                            .background(NovaColors.Surface)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 18.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.appTitle,
                            color = NovaColors.Primary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        navItems.forEach { item ->
                            val isSelected = selectedSection == item.section
                            FocusableCard(
                                onClick = { viewModel.selectSection(item.section) },
                                selected = isSelected,
                                containerColor = if (isSelected) NovaColors.Primary.copy(alpha = 0.16f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (isSelected) NovaColors.Primary else NovaColors.TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = item.label,
                                        color = if (isSelected) NovaColors.TextPrimary else NovaColors.TextSecondary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        SectionContent(
                            section = selectedSection,
                            viewModel = viewModel,
                            onOpenAddAccount = { showAddAccountDialog = true },
                            onRequestParentalPin = { cb -> pendingPinCallback = cb }
                        )
                    }
                }
            } else {
                // Mobile Portrait Layout with Bottom Navigation
                val primaryMobileItems = remember(navItems) {
                    navItems.filter {
                        it.section in listOf(
                            MainSection.HOME,
                            MainSection.LIVE,
                            MainSection.MOVIES,
                            MainSection.SERIES,
                            MainSection.YOUTUBE
                        )
                    }
                }
                Scaffold(
                    containerColor = NovaColors.Background,
                    topBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(NovaColors.Surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.appTitle, color = NovaColors.Primary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    MainSection.FAVORITES to Icons.Default.Favorite,
                                    MainSection.ACCOUNTS to Icons.Default.AccountCircle,
                                    MainSection.SETTINGS to Icons.Default.Settings
                                ).forEach { (sec, ic) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selectedSection == sec) NovaColors.Primary.copy(alpha = 0.2f)
                                                else Color.Transparent
                                            )
                                    ) {
                                        androidx.compose.material3.IconButton(onClick = { viewModel.selectSection(sec) }) {
                                            Icon(
                                                ic,
                                                contentDescription = null,
                                                tint = if (selectedSection == sec) NovaColors.Primary else NovaColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(containerColor = NovaColors.Surface) {
                            primaryMobileItems.forEach { item ->
                                val isSelected = selectedSection == item.section
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { viewModel.selectSection(item.section) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, fontSize = 11.sp, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NovaColors.Primary,
                                        selectedTextColor = NovaColors.Primary,
                                        unselectedIconColor = NovaColors.TextSecondary,
                                        unselectedTextColor = NovaColors.TextSecondary,
                                        indicatorColor = NovaColors.Primary.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        SectionContent(
                            section = selectedSection,
                            viewModel = viewModel,
                            onOpenAddAccount = { showAddAccountDialog = true },
                            onRequestParentalPin = { cb -> pendingPinCallback = cb }
                        )
                    }
                }
            }

            // Fullscreen Pro Media3 Player Overlay
            if (activePlayback != null) {
                ProMediaPlayerScreen(
                    playback = activePlayback!!,
                    viewModel = viewModel,
                    isInPipMode = isInPipMode,
                    onClose = { viewModel.closePlayer() }
                )
            }

            // Add Account Dialog
            if (showAddAccountDialog) {
                AddXtreamAccountDialog(
                    viewModel = viewModel,
                    onDismiss = { showAddAccountDialog = false }
                )
            }

            // Parental PIN Unlock Dialog
            if (pendingPinCallback != null) {
                ParentalPinDialog(
                    onVerify = { pin -> viewModel.verifyParentalPin(pin) },
                    onDismiss = { pendingPinCallback = null },
                    onUnlocked = { pendingPinCallback?.invoke() }
                )
            }

            // Top-Priority Fullscreen Adhan Overlay (pauses/closes IPTV & YouTube automatically!)
            if (activeAdhan != null) {
                BackHandler(enabled = true) {
                    viewModel.dismissAdhanAlert()
                }
                AdhanOverlayScreen(
                    alert = activeAdhan!!,
                    playAudio = settings.adhanPlayAudio,
                    onDismiss = { viewModel.dismissAdhanAlert() }
                )
            }
        }
    }
}

@Composable
private fun SectionContent(
    section: MainSection,
    viewModel: MainViewModel,
    onOpenAddAccount: () -> Unit,
    onRequestParentalPin: (onUnlocked: () -> Unit) -> Unit
) {
    when (section) {
        MainSection.HOME -> HomeScreen(viewModel, onOpenAddAccount)
        MainSection.LIVE -> LiveTvScreen(viewModel, onRequestParentalPin)
        MainSection.MOVIES -> MoviesScreen(viewModel, onRequestParentalPin)
        MainSection.SERIES -> SeriesScreen(viewModel, onRequestParentalPin)
        MainSection.YOUTUBE -> YouTubeScreen(
            viewModel = viewModel,
            onNavigateBack = { viewModel.selectSection(MainSection.HOME) }
        )
        MainSection.FAVORITES -> FavoritesScreen(viewModel)
        MainSection.ACCOUNTS -> AccountsScreen(viewModel, onOpenAddAccount)
        MainSection.SETTINGS -> SettingsScreen(viewModel)
    }
}
