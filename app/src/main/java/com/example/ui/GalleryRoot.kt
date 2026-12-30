package com.example.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Album
import com.example.data.model.AlbumKind
import com.example.data.model.AppScreen
import com.example.data.model.MainTab
import com.example.data.model.MediaItem
import com.example.ui.components.AlbumPickerSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MediaDetailsSheet
import com.example.ui.components.SortBottomSheet
import com.example.ui.components.SplashOverlay
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.PhotosScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.viewmodel.GalleryViewModel
import com.example.util.PermissionUtils
import com.example.util.ShareUtils

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainDestinations = listOf(
    NavDestination(MainTab.PHOTOS, R.string.nav_photos, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_photos"),
    NavDestination(MainTab.ALBUMS, R.string.nav_albums, Icons.Filled.ViewAgenda, Icons.Outlined.ViewAgenda, "nav_albums"),
    NavDestination(MainTab.VIDEOS, R.string.nav_videos, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_videos"),
    NavDestination(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun GalleryRoot(viewModel: GalleryViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by remember { mutableStateOf(true) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreateAlbumDialog by remember { mutableStateOf(false) }
    var albumToRename by remember { mutableStateOf<Album?>(null) }
    var albumToDelete by remember { mutableStateOf<Album?>(null) }
    var itemToRename by remember { mutableStateOf<MediaItem?>(null) }
    var itemsToMove by remember { mutableStateOf<List<MediaItem>?>(null) }
    var itemsToCopy by remember { mutableStateOf<List<MediaItem>?>(null) }
    var itemsToDeleteForever by remember { mutableStateOf<List<MediaItem>?>(null) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndScan()
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndScan()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.consentRequestEvents.collect { intentSender ->
            consentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val requestPermissions: () -> Unit = {
        permissionLauncher.launch(PermissionUtils.requiredMediaPermissions())
    }

    BackHandler(enabled = uiState.isSelectionMode || uiState.isSearchActive) {
        viewModel.popScreen()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val showChromeNav = uiState.currentScreen is AppScreen.Main && !uiState.isSelectionMode

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showChromeNav && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 2.dp
                        ) {
                            mainDestinations.forEach { dest ->
                                val selected = uiState.currentTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showChromeNav && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            mainDestinations.forEach { dest ->
                                val selected = uiState.currentTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = uiState.currentScreen,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "screen_transition"
                        ) { screen ->
                            when (screen) {
                                AppScreen.Main -> {
                                    when (uiState.currentTab) {
                                        MainTab.PHOTOS -> PhotosScreen(
                                            uiState = uiState,
                                            onRequestPermission = requestPermissions,
                                            onOpenAppSettings = openAppSettings,
                                            onToggleSearch = { viewModel.setSearchActive(!uiState.isSearchActive) },
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onOpenSortSheet = { showSortSheet = true },
                                            onCycleGridColumns = {
                                                val next = when (uiState.preferences.gridColumns) {
                                                    2 -> 3; 3 -> 4; 4 -> 5; else -> 2
                                                }
                                                viewModel.setGridColumns(next)
                                            },
                                            onOpenViewer = viewModel::openViewer,
                                            onToggleSelect = viewModel::toggleSelection,
                                            onSelectAll = viewModel::selectAll,
                                            onClearSelection = viewModel::clearSelection,
                                            onShareSelected = { ShareUtils.shareMedia(context, it); viewModel.clearSelection() },
                                            onFavoriteSelected = { viewModel.setFavoritesBatch(it, true) },
                                            onMoveSelected = { itemsToMove = it },
                                            onHideSelected = { viewModel.requestHideToVault(it) },
                                            onDeleteSelected = { viewModel.requestTrash(it, moveToTrash = true) }
                                        )
                                        MainTab.ALBUMS -> AlbumsScreen(
                                            uiState = uiState,
                                            onToggleSearch = { viewModel.setSearchActive(!uiState.isSearchActive) },
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onOpenAlbum = { viewModel.openScreen(AppScreen.AlbumDetail(it)) },
                                            onOpenFavorites = {
                                                val favAlbum = uiState.smartAlbums.first { it.kind == AlbumKind.FAVORITES }
                                                viewModel.openScreen(AppScreen.AlbumDetail(favAlbum))
                                            },
                                            onOpenVault = { viewModel.openScreen(AppScreen.PrivateVault) },
                                            onOpenTrash = { viewModel.openScreen(AppScreen.Trash) },
                                            onCreateAlbumClick = { showCreateAlbumDialog = true },
                                            onRenameAlbumClick = { albumToRename = it },
                                            onDeleteAlbumClick = { albumToDelete = it }
                                        )
                                        MainTab.VIDEOS -> VideosScreen(
                                            uiState = uiState,
                                            onRequestPermission = requestPermissions,
                                            onOpenAppSettings = openAppSettings,
                                            onToggleSearch = { viewModel.setSearchActive(!uiState.isSearchActive) },
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onOpenSortSheet = { showSortSheet = true },
                                            onOpenViewer = viewModel::openViewer,
                                            onToggleSelect = viewModel::toggleSelection,
                                            onSelectAll = viewModel::selectAll,
                                            onClearSelection = viewModel::clearSelection,
                                            onShareSelected = { ShareUtils.shareMedia(context, it); viewModel.clearSelection() },
                                            onFavoriteSelected = { viewModel.setFavoritesBatch(it, true) },
                                            onMoveSelected = { itemsToMove = it },
                                            onHideSelected = { viewModel.requestHideToVault(it) },
                                            onDeleteSelected = { viewModel.requestTrash(it, moveToTrash = true) }
                                        )
                                        MainTab.SETTINGS -> SettingsScreen(
                                            uiState = uiState,
                                            onSelectTheme = viewModel::setThemeMode,
                                            onSelectGridColumns = viewModel::setGridColumns,
                                            onOpenSortSheet = { showSortSheet = true },
                                            onToggleVideoAutoplay = viewModel::setVideoAutoplay,
                                            onToggleShowFilenames = viewModel::setShowFilenames,
                                            onOpenVault = { viewModel.openScreen(AppScreen.PrivateVault) },
                                            onOpenTrash = { viewModel.openScreen(AppScreen.Trash) },
                                            onRescanMedia = {
                                                viewModel.refreshPermissionsAndScan()
                                                viewModel.emitMessage("Rescanning device media…")
                                            },
                                            onOpenAppSettings = openAppSettings
                                        )
                                    }
                                }
                                is AppScreen.AlbumDetail -> AlbumDetailScreen(
                                    album = screen.album,
                                    uiState = uiState,
                                    onBack = { viewModel.popScreen() },
                                    onOpenSortSheet = { showSortSheet = true },
                                    onRenameAlbum = { albumToRename = it },
                                    onDeleteAlbum = { albumToDelete = it },
                                    onOpenViewer = viewModel::openViewer,
                                    onToggleSelect = viewModel::toggleSelection,
                                    onSelectAll = viewModel::selectAll,
                                    onClearSelection = viewModel::clearSelection,
                                    onShareSelected = { ShareUtils.shareMedia(context, it); viewModel.clearSelection() },
                                    onFavoriteSelected = { viewModel.setFavoritesBatch(it, true) },
                                    onMoveSelected = { itemsToMove = it },
                                    onHideSelected = { viewModel.requestHideToVault(it) },
                                    onDeleteSelected = { viewModel.requestTrash(it, moveToTrash = true) }
                                )
                                AppScreen.Trash -> TrashScreen(
                                    uiState = uiState,
                                    onBack = { viewModel.popScreen() },
                                    onOpenViewer = viewModel::openViewer,
                                    onToggleSelect = viewModel::toggleSelection,
                                    onSelectAll = viewModel::selectAll,
                                    onClearSelection = viewModel::clearSelection,
                                    onRestoreSelected = { viewModel.requestTrash(it, moveToTrash = false) },
                                    onDeleteForeverSelected = { itemsToDeleteForever = it },
                                    onEmptyTrash = { showEmptyTrashConfirm = true }
                                )
                                AppScreen.PrivateVault -> PrivateVaultScreen(
                                    uiState = uiState,
                                    onVerifyPin = viewModel::verifyVaultPin,
                                    onSavePin = viewModel::setVaultPin,
                                    onUnlock = viewModel::unlockVault,
                                    onLock = viewModel::lockVault,
                                    onBack = { viewModel.popScreen() },
                                    onOpenViewer = viewModel::openViewer,
                                    onToggleSelect = viewModel::toggleSelection,
                                    onSelectAll = viewModel::selectAll,
                                    onClearSelection = viewModel::clearSelection,
                                    onShareSelected = { ShareUtils.shareMedia(context, it); viewModel.clearSelection() },
                                    onUnhideSelected = { viewModel.unhideFromVault(it) },
                                    onDeleteSelected = { viewModel.requestTrash(it, moveToTrash = true) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Photo / Video Viewer overlay
        val viewer = uiState.viewerState
        if (viewer != null) {
            val favKeys = remember(uiState.favorites) { uiState.favorites.mapTo(HashSet()) { it.stableKey } }
            MediaViewerScreen(
                items = viewer.items,
                initialIndex = viewer.initialIndex,
                autoPlayVideos = uiState.preferences.videoAutoplay,
                favoriteKeys = favKeys,
                onClose = viewModel::closeViewer,
                onToggleFavorite = viewModel::toggleFavorite,
                onShare = { ShareUtils.shareMedia(context, listOf(it)) },
                onOpenDetails = viewModel::openDetails,
                onRename = { itemToRename = it },
                onMove = { itemsToMove = listOf(it) },
                onCopy = { itemsToCopy = listOf(it) },
                onHideToVault = { viewModel.requestHideToVault(listOf(it)) },
                onUnhideFromVault = { viewModel.unhideFromVault(listOf(it)) },
                onRestore = { viewModel.requestTrash(listOf(it), moveToTrash = false) },
                onDelete = { item ->
                    if (item.isTrashed) itemsToDeleteForever = listOf(item)
                    else viewModel.requestTrash(listOf(item), moveToTrash = true)
                }
            )
        }

        // Modal sheets & dialogs
        if (showSortSheet) {
            SortBottomSheet(
                currentSort = uiState.preferences.sortOption,
                onSelectSort = viewModel::setSortOption,
                onDismiss = { showSortSheet = false }
            )
        }

        uiState.detailsSheet?.let { details ->
            MediaDetailsSheet(
                details = details,
                onDismiss = viewModel::closeDetails
            )
        }

        if (showCreateAlbumDialog) {
            TextInputDialog(
                title = stringResource(R.string.album_create_new),
                initialValue = "",
                hint = stringResource(R.string.album_name_hint),
                confirmLabel = stringResource(R.string.action_create),
                onConfirm = viewModel::createCustomAlbum,
                onDismiss = { showCreateAlbumDialog = false }
            )
        }

        albumToRename?.let { album ->
            TextInputDialog(
                title = stringResource(R.string.album_rename),
                initialValue = album.name,
                hint = stringResource(R.string.album_name_hint),
                confirmLabel = stringResource(R.string.action_save),
                onConfirm = { newName ->
                    album.customAlbumDbId?.let { id -> viewModel.renameCustomAlbum(id, newName) }
                },
                onDismiss = { albumToRename = null }
            )
        }

        albumToDelete?.let { album ->
            ConfirmActionDialog(
                title = stringResource(R.string.album_delete),
                message = "Delete \"${album.name}\"? Your original photos and videos will remain safely on your device.",
                confirmLabel = stringResource(R.string.action_delete),
                isDestructive = true,
                onConfirm = {
                    album.customAlbumDbId?.let { id -> viewModel.deleteCustomAlbum(id, album.name) }
                },
                onDismiss = { albumToDelete = null }
            )
        }

        itemToRename?.let { item ->
            val currentBase = item.displayName.substringBeforeLast('.', item.displayName)
            TextInputDialog(
                title = stringResource(R.string.action_rename),
                initialValue = currentBase,
                hint = "File name",
                confirmLabel = stringResource(R.string.action_save),
                onConfirm = { newName -> viewModel.requestRename(item, newName) },
                onDismiss = { itemToRename = null }
            )
        }

        itemsToMove?.let { moveList ->
            AlbumPickerSheet(
                title = "Move ${moveList.size} item(s) to…",
                customAlbums = uiState.customAlbums,
                deviceAlbums = uiState.deviceAlbums,
                onPickCustomAlbum = { album ->
                    viewModel.moveMedia(moveList, album.name, album.customAlbumDbId)
                },
                onPickFolder = { folder ->
                    viewModel.moveMedia(moveList, folder, null)
                },
                onDismiss = { itemsToMove = null }
            )
        }

        itemsToCopy?.let { copyList ->
            AlbumPickerSheet(
                title = "Copy ${copyList.size} item(s) to…",
                customAlbums = uiState.customAlbums,
                deviceAlbums = uiState.deviceAlbums,
                onPickCustomAlbum = { album ->
                    viewModel.copyMedia(copyList, album.name, album.customAlbumDbId)
                },
                onPickFolder = { folder ->
                    viewModel.copyMedia(copyList, folder, null)
                },
                onDismiss = { itemsToCopy = null }
            )
        }

        itemsToDeleteForever?.let { deleteList ->
            ConfirmActionDialog(
                title = "Delete permanently?",
                message = "Delete ${deleteList.size} item(s) permanently? This cannot be undone.",
                confirmLabel = stringResource(R.string.action_delete_permanently),
                isDestructive = true,
                onConfirm = { viewModel.requestDeleteForever(deleteList) },
                onDismiss = { itemsToDeleteForever = null }
            )
        }

        if (showEmptyTrashConfirm) {
            ConfirmActionDialog(
                title = "Empty Recently Deleted?",
                message = "All ${uiState.trashedMedia.size} item(s) in Trash will be permanently deleted.",
                confirmLabel = stringResource(R.string.action_empty_trash),
                isDestructive = true,
                onConfirm = { viewModel.requestDeleteForever(uiState.trashedMedia) },
                onDismiss = { showEmptyTrashConfirm = false }
            )
        }

        // Branded splash screen overlay
        SplashOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}
