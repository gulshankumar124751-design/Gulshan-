package com.example.ui.viewmodel

import android.app.Application
import android.content.IntentSender
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlbumMediaCrossRef
import com.example.data.local.CustomAlbumEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.GalleryDatabase
import com.example.data.local.GalleryPreferences
import com.example.data.local.PreferencesManager
import com.example.data.model.Album
import com.example.data.model.AlbumKind
import com.example.data.model.AppScreen
import com.example.data.model.MainTab
import com.example.data.model.MediaDetails
import com.example.data.model.MediaItem
import com.example.data.model.PendingMediaAction
import com.example.data.model.PermissionState
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import com.example.data.repository.MediaStoreRepository
import com.example.data.repository.OpResult
import com.example.data.repository.VaultRepository
import com.example.util.PermissionUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ViewerState(
    val items: List<MediaItem>,
    val initialIndex: Int,
    val sourceLabel: String
)

data class GalleryUiState(
    val permissionState: PermissionState = PermissionState.NONE,
    val isLoading: Boolean = false,
    val allMedia: List<MediaItem> = emptyList(),
    val videos: List<MediaItem> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val trashedMedia: List<MediaItem> = emptyList(),
    val vaultMedia: List<MediaItem> = emptyList(),
    val deviceAlbums: List<Album> = emptyList(),
    val customAlbums: List<Album> = emptyList(),
    val allAlbumMediaMap: Map<Long, Set<String>> = emptyMap(),
    val totalLibraryBytes: Long = 0L,
    val preferences: GalleryPreferences = GalleryPreferences(),
    val currentTab: MainTab = MainTab.PHOTOS,
    val screenStack: List<AppScreen> = listOf(AppScreen.Main),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selectedKeys: Set<String> = emptySet(),
    val isVaultUnlocked: Boolean = false,
    val viewerState: ViewerState? = null,
    val detailsSheet: MediaDetails? = null,
    val isLoadingDetails: Boolean = false
) {
    val currentScreen: AppScreen get() = screenStack.lastOrNull() ?: AppScreen.Main
    val isSelectionMode: Boolean get() = selectedKeys.isNotEmpty()

    val smartAlbums: List<Album>
        get() = listOf(
            Album(
                id = "smart_favorites",
                name = "Favorites",
                kind = AlbumKind.FAVORITES,
                coverUri = favorites.firstOrNull()?.uri,
                coverIsVideo = favorites.firstOrNull()?.isVideo ?: false,
                itemCount = favorites.size
            ),
            Album(
                id = "smart_vault",
                name = "Private Vault",
                kind = AlbumKind.PRIVATE_VAULT,
                coverUri = null,
                itemCount = vaultMedia.size
            ),
            Album(
                id = "smart_trash",
                name = "Recently Deleted",
                kind = AlbumKind.TRASH,
                coverUri = trashedMedia.firstOrNull()?.uri,
                coverIsVideo = trashedMedia.firstOrNull()?.isVideo ?: false,
                itemCount = trashedMedia.size
            )
        )
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val database = GalleryDatabase.getInstance(application)
    private val dao = database.galleryDao()
    val preferencesManager = PreferencesManager(application)
    val mediaStoreRepo = MediaStoreRepository(application)
    private val vaultRepo = VaultRepository(application, dao, mediaStoreRepo)

    private val _permissionState = MutableStateFlow(PermissionUtils.checkMediaPermissionState(application))
    private val _isLoading = MutableStateFlow(false)
    private val _rawMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _rawTrashedMedia = MutableStateFlow<List<MediaItem>>(emptyList())

    private val _currentTab = MutableStateFlow(MainTab.PHOTOS)
    private val _screenStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Main))
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchActive = MutableStateFlow(false)
    private val _selectedKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _isVaultUnlocked = MutableStateFlow(false)
    private val _viewerState = MutableStateFlow<ViewerState?>(null)
    private val _detailsSheet = MutableStateFlow<MediaDetails?>(null)
    private val _isLoadingDetails = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _consentRequestEvents = MutableSharedFlow<IntentSender>(extraBufferCapacity = 4)
    val consentRequestEvents: SharedFlow<IntentSender> = _consentRequestEvents.asSharedFlow()

    private var pendingConsentAction: PendingMediaAction? = null
    private var scanJob: Job? = null

    private val favoriteKeysFlow = dao.observeFavoriteKeys()
    private val customAlbumsFlow = dao.observeCustomAlbums()
    private val albumCrossRefsFlow = dao.observeAllAlbumMedia()
    private val vaultMediaFlow = vaultRepo.observeVaultMedia()
    private val trashedVaultFlow = vaultRepo.observeTrashedVaultMedia()

    val uiState: StateFlow<GalleryUiState> = combine(
        combine(_permissionState, _isLoading, _rawMedia, _rawTrashedMedia, preferencesManager.preferencesFlow) { perm, loading, raw, trash, prefs ->
            Tuple5(perm, loading, raw, trash, prefs)
        },
        combine(favoriteKeysFlow, customAlbumsFlow, albumCrossRefsFlow, vaultMediaFlow, trashedVaultFlow) { favs, custom, refs, vault, trashedVault ->
            Tuple5(favs, custom, refs, vault, trashedVault)
        },
        combine(_currentTab, _screenStack, _searchQuery, _isSearchActive, _selectedKeys) { tab, stack, query, searchActive, selected ->
            Tuple5(tab, stack, query, searchActive, selected)
        },
        combine(_isVaultUnlocked, _viewerState, _detailsSheet, _isLoadingDetails) { unlocked, viewer, details, loadingDetails ->
            Tuple4(unlocked, viewer, details, loadingDetails)
        }
    ) { core, room, nav, overlay ->
        val (perm, loading, rawMedia, rawTrash, prefs) = core
        val (favKeysList, customEntities, crossRefs, vaultItems, trashedVaultItems) = room
        val (tab, stack, query, searchActive, selected) = nav
        val (vaultUnlocked, viewer, details, loadingDetails) = overlay

        val favKeys = favKeysList.toHashSet()
        val enriched = rawMedia.map { item ->
            item.copy(isFavorite = item.isFavorite || favKeys.contains(item.stableKey))
        }
        val sortedMedia = applySort(enriched, prefs.sortOption)
        val sortedVideos = sortedMedia.filter { it.isVideo }
        val favorites = sortedMedia.filter { it.isFavorite }

        val albumMediaMap = crossRefs.groupBy { it.albumId }
            .mapValues { (_, list) -> list.mapTo(HashSet()) { it.mediaKey } }

        val mediaByKey = sortedMedia.associateBy { it.stableKey }

        val deviceAlbums = sortedMedia
            .groupBy { it.bucketId }
            .map { (bucketId, items) ->
                val first = items.first()
                Album(
                    id = "bucket_$bucketId",
                    name = first.bucketName,
                    kind = AlbumKind.DEVICE,
                    coverUri = first.uri,
                    coverIsVideo = first.isVideo,
                    itemCount = items.size,
                    bucketId = bucketId,
                    relativePath = first.relativePath
                )
            }
            .sortedWith(compareByDescending<Album> { it.name.equals("Camera", ignoreCase = true) }
                .thenByDescending { it.itemCount })

        val customAlbums = customEntities.map { entity ->
            val keys = albumMediaMap[entity.id].orEmpty()
            val members = keys.mapNotNull { mediaByKey[it] }
            val cover = members.maxByOrNull { it.effectiveDateMs }
            Album(
                id = "custom_${entity.id}",
                name = entity.name,
                kind = AlbumKind.CUSTOM,
                coverUri = cover?.uri,
                coverIsVideo = cover?.isVideo ?: false,
                itemCount = members.size,
                customAlbumDbId = entity.id
            )
        }

        val combinedTrash = (rawTrash + trashedVaultItems)
            .sortedByDescending { it.dateExpiresSec }

        val totalBytes = sortedMedia.sumOf { it.sizeBytes } + vaultItems.sumOf { it.sizeBytes }

        GalleryUiState(
            permissionState = perm,
            isLoading = loading,
            allMedia = sortedMedia,
            videos = sortedVideos,
            favorites = favorites,
            trashedMedia = combinedTrash,
            vaultMedia = applySort(vaultItems, prefs.sortOption),
            deviceAlbums = deviceAlbums,
            customAlbums = customAlbums,
            allAlbumMediaMap = albumMediaMap,
            totalLibraryBytes = totalBytes,
            preferences = prefs,
            currentTab = tab,
            screenStack = stack,
            searchQuery = query,
            isSearchActive = searchActive,
            selectedKeys = selected,
            isVaultUnlocked = vaultUnlocked,
            viewerState = viewer,
            detailsSheet = details,
            isLoadingDetails = loadingDetails
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState()
    )

    init {
        refreshPermissionsAndScan()
        observeMediaChanges()
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observeMediaChanges() {
        viewModelScope.launch {
            mediaStoreRepo.observeMediaChanges()
                .debounce(450L)
                .collect {
                    if (_permissionState.value != PermissionState.NONE) {
                        scanMedia(silent = true)
                    }
                }
        }
    }

    fun refreshPermissionsAndScan() {
        val state = PermissionUtils.checkMediaPermissionState(getApplication())
        _permissionState.value = state
        if (state != PermissionState.NONE) {
            scanMedia(silent = false)
        } else {
            _rawMedia.value = emptyList()
            _rawTrashedMedia.value = emptyList()
        }
    }

    fun scanMedia(silent: Boolean = false) {
        if (_permissionState.value == PermissionState.NONE) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            if (!silent) _isLoading.value = true
            val media = mediaStoreRepo.loadAllMedia()
            val trashed = mediaStoreRepo.loadTrashedMedia()
            _rawMedia.value = media
            _rawTrashedMedia.value = trashed
            _isLoading.value = false
        }
    }

    // Navigation & tabs
    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
        _selectedKeys.value = emptySet()
        _searchQuery.value = ""
        _isSearchActive.value = false
        _screenStack.value = listOf(AppScreen.Main)
    }

    fun openScreen(screen: AppScreen) {
        _selectedKeys.value = emptySet()
        _screenStack.value = _screenStack.value + screen
    }

    fun popScreen(): Boolean {
        if (_viewerState.value != null) {
            _viewerState.value = null
            return true
        }
        if (_detailsSheet.value != null) {
            _detailsSheet.value = null
            return true
        }
        if (_selectedKeys.value.isNotEmpty()) {
            _selectedKeys.value = emptySet()
            return true
        }
        if (_isSearchActive.value) {
            _isSearchActive.value = false
            _searchQuery.value = ""
            return true
        }
        val stack = _screenStack.value
        if (stack.size > 1) {
            val popping = stack.last()
            if (popping is AppScreen.PrivateVault) {
                _isVaultUnlocked.value = false
            }
            _screenStack.value = stack.dropLast(1)
            return true
        }
        return false
    }

    // Search & Preferences
    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        preferencesManager.setThemeMode(mode)
    }

    fun setSortOption(option: SortOption) = viewModelScope.launch {
        preferencesManager.setSortOption(option)
    }

    fun setGridColumns(columns: Int) = viewModelScope.launch {
        preferencesManager.setGridColumns(columns)
    }

    fun setVideoAutoplay(enabled: Boolean) = viewModelScope.launch {
        preferencesManager.setVideoAutoplay(enabled)
    }

    fun setShowFilenames(show: Boolean) = viewModelScope.launch {
        preferencesManager.setShowFilenames(show)
    }

    // Selection
    fun toggleSelection(mediaKey: String) {
        val current = _selectedKeys.value
        _selectedKeys.value = if (current.contains(mediaKey)) current - mediaKey else current + mediaKey
    }

    fun selectAll(items: List<MediaItem>) {
        _selectedKeys.value = items.mapTo(HashSet()) { it.stableKey }
    }

    fun clearSelection() {
        _selectedKeys.value = emptySet()
    }

    // Viewer & Details
    fun openViewer(items: List<MediaItem>, index: Int, sourceLabel: String) {
        if (items.isEmpty()) return
        _viewerState.value = ViewerState(
            items = items,
            initialIndex = index.coerceIn(0, items.lastIndex),
            sourceLabel = sourceLabel
        )
    }

    fun closeViewer() {
        _viewerState.value = null
    }

    fun openDetails(item: MediaItem) {
        _isLoadingDetails.value = true
        viewModelScope.launch {
            val details = mediaStoreRepo.loadDetails(item)
            _detailsSheet.value = details
            _isLoadingDetails.value = false
        }
    }

    fun closeDetails() {
        _detailsSheet.value = null
    }

    // Favorites
    fun toggleFavorite(item: MediaItem) = viewModelScope.launch {
        if (item.isPrivate) return@launch
        if (item.isFavorite) {
            dao.removeFavorite(item.stableKey)
            emitMessage("Removed from Favorites")
        } else {
            dao.addFavorite(FavoriteEntity(item.stableKey))
            emitMessage("Added to Favorites")
        }
    }

    fun setFavoritesBatch(items: List<MediaItem>, favorite: Boolean) = viewModelScope.launch {
        items.filter { !it.isPrivate }.forEach { item ->
            if (favorite) dao.addFavorite(FavoriteEntity(item.stableKey))
            else dao.removeFavorite(item.stableKey)
        }
        clearSelection()
        emitMessage(if (favorite) "Added ${items.size} to Favorites" else "Removed from Favorites")
    }

    // Custom Albums CRUD
    fun createCustomAlbum(name: String) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isEmpty()) {
            emitMessage("Album name cannot be empty")
            return@launch
        }
        dao.insertAlbum(CustomAlbumEntity(name = clean))
        emitMessage("Created album \"$clean\"")
    }

    fun renameCustomAlbum(albumId: Long, newName: String) = viewModelScope.launch {
        val clean = newName.trim()
        if (clean.isEmpty()) return@launch
        dao.renameAlbum(albumId, clean)
        val current = _screenStack.value.lastOrNull()
        if (current is AppScreen.AlbumDetail && current.album.customAlbumDbId == albumId) {
            _screenStack.value = _screenStack.value.dropLast(1) +
                AppScreen.AlbumDetail(current.album.copy(name = clean))
        }
        emitMessage("Renamed album to \"$clean\"")
    }

    fun deleteCustomAlbum(albumId: Long, albumName: String) = viewModelScope.launch {
        dao.clearAlbumMedia(albumId)
        dao.deleteAlbum(albumId)
        val current = _screenStack.value.lastOrNull()
        if (current is AppScreen.AlbumDetail && current.album.customAlbumDbId == albumId) {
            _screenStack.value = _screenStack.value.dropLast(1)
        }
        emitMessage("Deleted album \"$albumName\"")
    }

    fun addMediaToCustomAlbum(items: List<MediaItem>, albumId: Long, albumName: String) = viewModelScope.launch {
        items.filter { !it.isPrivate }.forEach { item ->
            dao.addMediaToAlbum(AlbumMediaCrossRef(albumId = albumId, mediaKey = item.stableKey))
        }
        clearSelection()
        emitMessage("Added ${items.size} item(s) to \"$albumName\"")
    }

    fun removeMediaFromCustomAlbum(items: List<MediaItem>, albumId: Long) = viewModelScope.launch {
        items.forEach { dao.removeMediaFromAlbum(albumId, it.stableKey) }
        clearSelection()
        emitMessage("Removed ${items.size} item(s) from album")
    }

    // Rename
    fun requestRename(item: MediaItem, newName: String) = viewModelScope.launch {
        if (item.isPrivate) {
            val ok = vaultRepo.renameVaultItem(item, newName)
            emitMessage(if (ok) "Renamed successfully" else "Invalid file name")
            refreshViewerIfShowing(item.stableKey)
            return@launch
        }
        when (val result = mediaStoreRepo.renameMedia(item, newName)) {
            is OpResult.Success -> {
                emitMessage(result.message ?: "Renamed")
                scanMedia(silent = true)
            }
            is OpResult.NeedsConsent -> {
                pendingConsentAction = PendingMediaAction.Rename(item, newName)
                _consentRequestEvents.emit(result.intentSender)
            }
            is OpResult.Failure -> emitMessage(result.message)
        }
    }

    // Copy & Move
    fun copyMedia(items: List<MediaItem>, targetFolder: String, customAlbumId: Long?) = viewModelScope.launch {
        if (customAlbumId != null) {
            items.filter { !it.isPrivate }.forEach { item ->
                dao.addMediaToAlbum(AlbumMediaCrossRef(albumId = customAlbumId, mediaKey = item.stableKey))
            }
            clearSelection()
            emitMessage("Copied ${items.size} item(s) to \"$targetFolder\"")
            return@launch
        }
        var okCount = 0
        for (item in items) {
            if (mediaStoreRepo.copyMediaToFolder(item, targetFolder) != null) okCount++
        }
        clearSelection()
        if (okCount > 0) {
            scanMedia(silent = true)
            emitMessage("Copied $okCount item(s) to \"$targetFolder\"")
        } else {
            emitMessage("Copy failed")
        }
    }

    fun moveMedia(items: List<MediaItem>, targetFolder: String, customAlbumId: Long?) = viewModelScope.launch {
        if (customAlbumId != null) {
            items.filter { !it.isPrivate }.forEach { item ->
                dao.addMediaToAlbum(AlbumMediaCrossRef(albumId = customAlbumId, mediaKey = item.stableKey))
            }
            clearSelection()
            emitMessage("Added ${items.size} item(s) to \"$targetFolder\"")
            return@launch
        }

        val publicItems = items.filter { !it.isPrivate }
        if (publicItems.isEmpty()) return@launch

        var needsConsentSender: IntentSender? = null
        var moved = 0
        for (item in publicItems) {
            when (val res = mediaStoreRepo.moveMediaToFolder(item, targetFolder)) {
                is OpResult.Success -> moved++
                is OpResult.NeedsConsent -> {
                    needsConsentSender = res.intentSender
                    break
                }
                is OpResult.Failure -> {}
            }
        }

        if (needsConsentSender != null) {
            pendingConsentAction = PendingMediaAction.Move(publicItems, targetFolder, null)
            _consentRequestEvents.emit(needsConsentSender)
        } else {
            clearSelection()
            scanMedia(silent = true)
            emitMessage(if (moved > 0) "Moved $moved item(s) to \"$targetFolder\"" else "Move failed")
        }
    }

    // Trash & Restore & Permanent Delete
    fun requestTrash(items: List<MediaItem>, moveToTrash: Boolean) = viewModelScope.launch {
        val privateItems = items.filter { it.isPrivate }
        val publicItems = items.filter { !it.isPrivate }

        privateItems.forEach { vaultRepo.trashVaultItem(it, moveToTrash) }

        if (publicItems.isEmpty()) {
            clearSelection()
            closeViewerIfAffected(items)
            emitMessage(if (moveToTrash) "Moved to Recently Deleted" else "Restored")
            return@launch
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = mediaStoreRepo.buildTrashIntentSender(publicItems, moveToTrash)
            if (sender != null) {
                pendingConsentAction = PendingMediaAction.Trash(publicItems, moveToTrash)
                _consentRequestEvents.emit(sender)
            }
        } else {
            when (val res = mediaStoreRepo.deleteLegacy(publicItems)) {
                is OpResult.Success -> {
                    clearSelection()
                    closeViewerIfAffected(publicItems)
                    scanMedia(silent = true)
                    emitMessage(res.message ?: "Deleted")
                }
                is OpResult.NeedsConsent -> {
                    pendingConsentAction = PendingMediaAction.DeleteForever(publicItems)
                    _consentRequestEvents.emit(res.intentSender)
                }
                is OpResult.Failure -> emitMessage(res.message)
            }
        }
    }

    fun requestDeleteForever(items: List<MediaItem>) = viewModelScope.launch {
        val privateItems = items.filter { it.isPrivate }
        val publicItems = items.filter { !it.isPrivate }

        privateItems.forEach { vaultRepo.deleteVaultItemPermanently(it) }

        if (publicItems.isEmpty()) {
            clearSelection()
            closeViewerIfAffected(items)
            emitMessage("Permanently deleted ${privateItems.size} item(s)")
            return@launch
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = mediaStoreRepo.buildDeleteIntentSender(publicItems)
            if (sender != null) {
                pendingConsentAction = PendingMediaAction.DeleteForever(publicItems)
                _consentRequestEvents.emit(sender)
            }
        } else {
            when (val res = mediaStoreRepo.deleteLegacy(publicItems)) {
                is OpResult.Success -> {
                    clearSelection()
                    closeViewerIfAffected(publicItems)
                    scanMedia(silent = true)
                    emitMessage(res.message ?: "Deleted forever")
                }
                is OpResult.NeedsConsent -> {
                    pendingConsentAction = PendingMediaAction.DeleteForever(publicItems)
                    _consentRequestEvents.emit(res.intentSender)
                }
                is OpResult.Failure -> emitMessage(res.message)
            }
        }
    }

    // Private Vault
    fun requestHideToVault(items: List<MediaItem>) = viewModelScope.launch {
        val publicItems = items.filter { !it.isPrivate }
        if (publicItems.isEmpty()) return@launch

        var copiedCount = 0
        val copiedItems = mutableListOf<MediaItem>()
        for (item in publicItems) {
            if (vaultRepo.hideCopyToVault(item)) {
                copiedCount++
                copiedItems.add(item)
            }
        }
        if (copiedItems.isEmpty()) {
            emitMessage("Failed to copy item(s) to Vault")
            return@launch
        }

        // Remove originals from public MediaStore (user confirms on Android 11+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = mediaStoreRepo.buildDeleteIntentSender(copiedItems)
            if (sender != null) {
                pendingConsentAction = PendingMediaAction.HideToVault(copiedItems)
                _consentRequestEvents.emit(sender)
            }
        } else {
            mediaStoreRepo.deleteLegacy(copiedItems)
            clearSelection()
            closeViewerIfAffected(copiedItems)
            scanMedia(silent = true)
            emitMessage("Moved $copiedCount item(s) to Private Vault")
        }
    }

    fun unhideFromVault(items: List<MediaItem>) = viewModelScope.launch {
        var count = 0
        for (item in items.filter { it.isPrivate }) {
            if (vaultRepo.unhideItem(item)) count++
        }
        clearSelection()
        closeViewerIfAffected(items)
        scanMedia(silent = true)
        emitMessage(if (count > 0) "Unhidden $count item(s) back to gallery" else "Could not unhide item(s)")
    }

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    suspend fun verifyVaultPin(pin: String): Boolean = preferencesManager.verifyVaultPin(pin)

    suspend fun setVaultPin(pin: String) {
        preferencesManager.setVaultPin(pin)
        _isVaultUnlocked.value = true
        emitMessage("Private Vault PIN saved")
    }

    fun onConsentResult(granted: Boolean) {
        val action = pendingConsentAction
        pendingConsentAction = null
        if (!granted || action == null) {
            if (action is PendingMediaAction.HideToVault) {
                emitMessage("Saved copy in Private Vault. Original remains in gallery.")
            } else {
                emitMessage("Action cancelled")
            }
            return
        }

        viewModelScope.launch {
            when (action) {
                is PendingMediaAction.Trash -> {
                    clearSelection()
                    closeViewerIfAffected(action.items)
                    scanMedia(silent = true)
                    emitMessage(
                        if (action.moveToTrash) "Moved ${action.items.size} item(s) to Recently Deleted"
                        else "Restored ${action.items.size} item(s)"
                    )
                }
                is PendingMediaAction.DeleteForever -> {
                    action.items.forEach { dao.removeFavorite(it.stableKey); dao.removeMediaFromAllAlbums(it.stableKey) }
                    clearSelection()
                    closeViewerIfAffected(action.items)
                    scanMedia(silent = true)
                    emitMessage("Permanently deleted ${action.items.size} item(s)")
                }
                is PendingMediaAction.Rename -> {
                    val res = mediaStoreRepo.renameMedia(action.item, action.newName)
                    if (res is OpResult.Success) {
                        scanMedia(silent = true)
                        emitMessage(res.message ?: "Renamed")
                    } else if (res is OpResult.Failure) {
                        emitMessage(res.message)
                    }
                }
                is PendingMediaAction.Move -> {
                    var ok = 0
                    for (item in action.items) {
                        val res = mediaStoreRepo.moveMediaToFolder(item, action.targetFolder)
                        if (res is OpResult.Success) ok++
                    }
                    clearSelection()
                    scanMedia(silent = true)
                    emitMessage("Moved $ok item(s) to \"${action.targetFolder}\"")
                }
                is PendingMediaAction.HideToVault -> {
                    action.items.forEach { dao.removeFavorite(it.stableKey); dao.removeMediaFromAllAlbums(it.stableKey) }
                    clearSelection()
                    closeViewerIfAffected(action.items)
                    scanMedia(silent = true)
                    emitMessage("Hidden ${action.items.size} item(s) in Private Vault")
                }
            }
        }
    }

    private fun closeViewerIfAffected(items: List<MediaItem>) {
        val viewer = _viewerState.value ?: return
        val removedKeys = items.mapTo(HashSet()) { it.stableKey }
        val remaining = viewer.items.filterNot { removedKeys.contains(it.stableKey) }
        if (remaining.isEmpty()) {
            _viewerState.value = null
        } else if (remaining.size != viewer.items.size) {
            _viewerState.value = viewer.copy(
                items = remaining,
                initialIndex = viewer.initialIndex.coerceIn(0, remaining.lastIndex)
            )
        }
    }

    private fun refreshViewerIfShowing(mediaKey: String) {
        val viewer = _viewerState.value ?: return
        if (viewer.items.any { it.stableKey == mediaKey }) {
            _viewerState.value = null
        }
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun applySort(items: List<MediaItem>, sort: SortOption): List<MediaItem> {
        return when (sort) {
            SortOption.DATE_DESC -> items.sortedByDescending { it.effectiveDateMs }
            SortOption.DATE_ASC -> items.sortedBy { it.effectiveDateMs }
            SortOption.NAME_ASC -> items.sortedBy { it.displayName.lowercase() }
            SortOption.NAME_DESC -> items.sortedByDescending { it.displayName.lowercase() }
            SortOption.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
            SortOption.SIZE_ASC -> items.sortedBy { it.sizeBytes }
        }
    }

    fun getMediaForAlbum(album: Album): List<MediaItem> {
        val state = uiState.value
        return when (album.kind) {
            AlbumKind.FAVORITES -> state.favorites
            AlbumKind.TRASH -> state.trashedMedia
            AlbumKind.PRIVATE_VAULT -> state.vaultMedia
            AlbumKind.DEVICE -> state.allMedia.filter { it.bucketId == album.bucketId }
            AlbumKind.CUSTOM -> {
                val keys = state.allAlbumMediaMap[album.customAlbumDbId].orEmpty()
                state.allMedia.filter { keys.contains(it.stableKey) }
            }
        }
    }
}

private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
