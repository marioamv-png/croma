package com.croma.tv

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.croma.tv.ui.about.AboutScreen
import com.croma.tv.ui.browser.FileBrowserScreen
import com.croma.tv.ui.components.CromaBrandHeader
import com.croma.tv.ui.home.VideoLibraryScreen
import com.croma.tv.ui.network.NetworkScreen
import com.croma.tv.ui.player.PlayerScreen
import com.croma.tv.ui.playlists.PlaylistsScreen
import com.croma.tv.ui.settings.SettingsScreen
import com.croma.tv.ui.theme.CromaColors
import com.croma.tv.ui.theme.CromaTheme
import com.croma.tv.viewmodel.CromaSection
import com.croma.tv.viewmodel.CromaViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CromaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        handleIncomingIntent(intent)

        setContent {
            CromaTheme {
                CromaAppRoot(
                    viewModel = viewModel,
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        val isInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
        if (!isInPip && viewModel.isPlayerActive.value) {
            viewModel.playerController.pause()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.openExternalUri(uri)
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun CromaAppRoot(
    viewModel: CromaViewModel,
    onKeepScreenOnChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val isPlayerActive by viewModel.isPlayerActive.collectAsState()
    val settings by viewModel.settings.collectAsState()

    LaunchedEffect(isPlayerActive) {
        onKeepScreenOnChanged(isPlayerActive)
    }

    val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasStoragePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, storagePermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasStoragePermission = granted
        if (granted) {
            viewModel.refreshLibrary()
            viewModel.loadStorageRoots()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasStoragePermission) {
            permissionLauncher.launch(storagePermission)
        }
    }

    if (isPlayerActive) {
        PlayerScreen(
            controller = viewModel.playerController,
            seekStepSeconds = settings.seekStepSeconds,
            onExitPlayer = { viewModel.closePlayer() }
        )
    } else {
        CromaTvShell(
            viewModel = viewModel,
            hasStoragePermission = hasStoragePermission,
            onRequestPermission = { permissionLauncher.launch(storagePermission) }
        )
    }
}

@Composable
private fun CromaTvShell(
    viewModel: CromaViewModel,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val activeSection by viewModel.activeSection.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isLoadingLibrary by viewModel.isLoadingLibrary.collectAsState()

    val browserPath by viewModel.browserCurrentPath.collectAsState()
    val browserEntries by viewModel.browserEntries.collectAsState()
    val favoriteFolders by viewModel.favoriteFolders.collectAsState()
    val isLoadingBrowser by viewModel.isLoadingBrowser.collectAsState()

    val lanDevices by viewModel.lanDevices.collectAsState()
    val isScanningLan by viewModel.isScanningLan.collectAsState()
    val savedServers by viewModel.savedServers.collectAsState()
    val remoteUri by viewModel.remoteCurrentUri.collectAsState()
    val remoteEntries by viewModel.remoteEntries.collectAsState()
    val remoteLoading by viewModel.remoteLoading.collectAsState()
    val remoteError by viewModel.remoteError.collectAsState()

    val playlists by viewModel.playlists.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var railExpanded by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(if (railExpanded) 224.dp else 82.dp, label = "railWidth")

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(CromaColors.DisneyBackdropGradient)
    ) {
        // Disney+ Style Left Navigation Rail (sleek midnight gradient with glowing white/sapphire focus)
        Column(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF50A0D16), Color(0xE0111626))
                    )
                )
                .border(1.dp, Color(0x18FFFFFF))
                .onFocusChanged { focusState ->
                    railExpanded = focusState.hasFocus
                }
                .padding(horizontal = 14.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CromaBrandHeader(
                expanded = railExpanded,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )

            Spacer(Modifier.height(14.dp))

            val navItems = listOf(
                Triple(CromaSection.LIBRARY, "Videos", Icons.Rounded.Movie),
                Triple(CromaSection.BROWSER, "Directorios", Icons.Rounded.Folder),
                Triple(CromaSection.NETWORK, "Red y Streams", Icons.Rounded.Public),
                Triple(CromaSection.PLAYLISTS, "Listas", Icons.AutoMirrored.Rounded.PlaylistPlay),
                Triple(CromaSection.SETTINGS, "Ajustes", Icons.Rounded.Settings),
                Triple(CromaSection.ABOUT, "Acerca de", Icons.Rounded.Info)
            )

            navItems.forEach { (section, label, icon) ->
                TvNavRailItem(
                    label = label,
                    icon = icon,
                    selected = activeSection == section,
                    expanded = railExpanded,
                    onClick = { viewModel.selectSection(section) }
                )
            }

            Spacer(Modifier.weight(1f))

            if (railExpanded) {
                Text(
                    text = "Croma TV · LibVLC",
                    style = MaterialTheme.typography.labelMedium,
                    color = CromaColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }

        // Main Screen Content Pane
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            when (activeSection) {
                CromaSection.LIBRARY -> VideoLibraryScreen(
                    videos = videos,
                    folders = folders,
                    sortOrder = sortOrder,
                    viewMode = settings.videoViewMode,
                    searchQuery = searchQuery,
                    isLoading = isLoadingLibrary,
                    hasStoragePermission = hasStoragePermission,
                    thumbnailCache = viewModel.thumbnailCache,
                    onRequestPermission = onRequestPermission,
                    onRefresh = { viewModel.refreshLibrary() },
                    onSortChange = { viewModel.setSortOrder(it) },
                    onViewModeChange = { mode -> viewModel.updateSettings { it.copy(videoViewMode = mode) } },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onPlayVideo = { video, queue -> viewModel.openPlayer(video, queue) },
                    onPlayShuffled = { list -> viewModel.playShuffled(list) },
                    onOpenNetworkTab = { viewModel.selectSection(CromaSection.NETWORK) }
                )

                CromaSection.BROWSER -> FileBrowserScreen(
                    currentPath = browserPath,
                    entries = browserEntries,
                    favoriteFolders = favoriteFolders,
                    isLoading = isLoadingBrowser,
                    onOpenPath = { viewModel.openBrowserPath(it) },
                    onNavigateUp = { viewModel.navigateBrowserUp() },
                    onPlayFile = { viewModel.playBrowserEntry(it) },
                    onPlayFolderShuffled = { viewModel.playCurrentBrowserFolderShuffled() },
                    onToggleFavoriteFolder = { viewModel.toggleFavoriteFolder(it) }
                )

                CromaSection.NETWORK -> NetworkScreen(
                    lanDevices = lanDevices,
                    isScanningLan = isScanningLan,
                    savedServers = savedServers,
                    remoteBrowserUri = remoteUri,
                    remoteEntries = remoteEntries,
                    remoteLoading = remoteLoading,
                    remoteError = remoteError,
                    networkViewMode = settings.networkViewMode,
                    thumbnailCache = viewModel.thumbnailCache,
                    onNetworkViewModeChange = { mode ->
                        viewModel.updateSettings { it.copy(networkViewMode = mode) }
                    },
                    onScanLan = { viewModel.startLanScan() },
                    onBrowseRemote = { viewModel.browseRemoteUri(it) },
                    onNavigateRemoteBack = { viewModel.navigateRemoteBack() },
                    onPlayRemoteEntry = { viewModel.playRemoteEntry(it) },
                    onPlayRemoteFolderShuffled = { viewModel.playCurrentRemoteFolderShuffled() },
                    onPlayStreamUrl = { url, title -> viewModel.playStreamUrl(url, title) },
                    onSaveServer = { viewModel.saveNetworkServer(it) },
                    onDeleteServer = { viewModel.deleteNetworkServer(it) }
                )

                CromaSection.PLAYLISTS -> PlaylistsScreen(
                    playlists = playlists,
                    allLocalVideos = videos,
                    onCreatePlaylist = { name, items -> viewModel.createPlaylist(name, items) },
                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                    onPlayPlaylist = { viewModel.playPlaylist(it) },
                    onPlayPlaylistShuffled = { viewModel.playPlaylistShuffled(it) }
                )

                CromaSection.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onUpdateSettings = { viewModel.updateSettings(it) }
                )

                CromaSection.ABOUT -> AboutScreen()
            }
        }
    }
}

@Composable
private fun TvNavRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg by animateColorAsState(
        targetValue = when {
            isFocused -> Color(0x2EFFFFFF)
            selected -> Color(0x330063E5)
            else -> Color.Transparent
        },
        label = "navBg"
    )
    val contentColor = when {
        isFocused -> Color.White
        selected -> Color.White
        else -> CromaColors.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(
                if (isFocused) Modifier.border(2.dp, CromaColors.FocusBorder, RoundedCornerShape(10.dp))
                else if (selected) Modifier.border(1.dp, CromaColors.SapphireBright, RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
    ) {
        if (selected || isFocused) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (isFocused) Color.White else CromaColors.Cyan)
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(23.dp)
        )
        if (expanded) {
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
