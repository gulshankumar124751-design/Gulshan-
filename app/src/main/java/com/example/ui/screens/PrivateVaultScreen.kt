package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaGrid
import com.example.ui.components.PinPadView
import com.example.ui.viewmodel.GalleryUiState
import kotlinx.coroutines.launch

private enum class PinFlowMode {
    UNLOCK,
    SETUP_FIRST,
    SETUP_CONFIRM,
    CHANGE_OLD
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultScreen(
    uiState: GalleryUiState,
    onVerifyPin: suspend (String) -> Boolean,
    onSavePin: suspend (String) -> Unit,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, Int, String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<MediaItem>) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItem>) -> Unit,
    onUnhideSelected: (List<MediaItem>) -> Unit,
    onDeleteSelected: (List<MediaItem>) -> Unit
) {
    BackHandler {
        onLock()
        onBack()
    }

    val scope = rememberCoroutineScope()
    val hasPin = uiState.preferences.hasVaultPin
    var changingPin by remember { mutableStateOf(false) }

    var flowMode by remember(hasPin, changingPin) {
        mutableStateOf(
            when {
                changingPin -> PinFlowMode.CHANGE_OLD
                !hasPin -> PinFlowMode.SETUP_FIRST
                else -> PinFlowMode.UNLOCK
            }
        )
    }
    var enteredPin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var errorTick by remember { mutableIntStateOf(0) }

    val items = uiState.vaultMedia
    val selectedItems = remember(items, uiState.selectedKeys) {
        items.filter { uiState.selectedKeys.contains(it.stableKey) }
    }

    val showPinGate = !uiState.isVaultUnlocked || changingPin

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isSelectionMode && !showPinGate) {
            SelectionTopBar(
                selectedCount = selectedItems.size,
                onClear = onClearSelection,
                onSelectAll = { onSelectAll(items) }
            )
        } else {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        if (changingPin) {
                            changingPin = false
                            enteredPin = ""
                            errorMessage = null
                        } else {
                            onLock()
                            onBack()
                        }
                    }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.album_private_vault),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        if (!showPinGate) {
                            Text(
                                text = "${items.size} hidden items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!showPinGate) {
                        IconButton(
                            onClick = {
                                enteredPin = ""
                                firstPin = ""
                                errorMessage = null
                                changingPin = true
                            },
                            modifier = Modifier.testTag("vault_change_pin_button")
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = "Change PIN")
                        }
                        IconButton(
                            onClick = {
                                onLock()
                                enteredPin = ""
                            },
                            modifier = Modifier.testTag("vault_lock_button")
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Lock Vault")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }

        if (showPinGate) {
            val (title, subtitle) = when (flowMode) {
                PinFlowMode.UNLOCK -> stringResource(R.string.vault_unlock_title) to stringResource(R.string.vault_unlock_subtitle)
                PinFlowMode.SETUP_FIRST -> stringResource(R.string.vault_setup_title) to stringResource(R.string.vault_setup_subtitle)
                PinFlowMode.SETUP_CONFIRM -> stringResource(R.string.vault_confirm_title) to stringResource(R.string.vault_confirm_subtitle)
                PinFlowMode.CHANGE_OLD -> stringResource(R.string.vault_change_old_title) to stringResource(R.string.vault_change_old_subtitle)
            }

            PinPadView(
                title = title,
                subtitle = subtitle,
                enteredPin = enteredPin,
                errorMessage = errorMessage,
                errorTick = errorTick,
                onBackspace = {
                    if (enteredPin.isNotEmpty()) {
                        enteredPin = enteredPin.dropLast(1)
                        errorMessage = null
                    }
                },
                onDigit = { digit ->
                    if (enteredPin.length < 4) {
                        errorMessage = null
                        enteredPin += digit
                        if (enteredPin.length == 4) {
                            val candidate = enteredPin
                            scope.launch {
                                when (flowMode) {
                                    PinFlowMode.UNLOCK -> {
                                        if (onVerifyPin(candidate)) {
                                            enteredPin = ""
                                            onUnlock()
                                        } else {
                                            errorMessage = "Incorrect PIN. Try again."
                                            errorTick++
                                            enteredPin = ""
                                        }
                                    }
                                    PinFlowMode.CHANGE_OLD -> {
                                        if (onVerifyPin(candidate)) {
                                            enteredPin = ""
                                            flowMode = PinFlowMode.SETUP_FIRST
                                        } else {
                                            errorMessage = "Incorrect PIN. Try again."
                                            errorTick++
                                            enteredPin = ""
                                        }
                                    }
                                    PinFlowMode.SETUP_FIRST -> {
                                        firstPin = candidate
                                        enteredPin = ""
                                        flowMode = PinFlowMode.SETUP_CONFIRM
                                    }
                                    PinFlowMode.SETUP_CONFIRM -> {
                                        if (candidate == firstPin) {
                                            onSavePin(candidate)
                                            enteredPin = ""
                                            firstPin = ""
                                            changingPin = false
                                            onUnlock()
                                        } else {
                                            errorMessage = "PINs do not match. Try again."
                                            errorTick++
                                            enteredPin = ""
                                            firstPin = ""
                                            flowMode = PinFlowMode.SETUP_FIRST
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )
        } else {
            Box(modifier = Modifier.weight(1f)) {
                if (items.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Lock,
                        title = stringResource(R.string.empty_vault_title),
                        subtitle = stringResource(R.string.empty_vault_subtitle)
                    )
                } else {
                    MediaGrid(
                        items = items,
                        preferredColumns = uiState.preferences.gridColumns,
                        sortOption = uiState.preferences.sortOption,
                        selectedKeys = uiState.selectedKeys,
                        isSelectionMode = uiState.isSelectionMode,
                        showFilenames = uiState.preferences.showFilenames,
                        contentPadding = PaddingValues(bottom = if (uiState.isSelectionMode) 84.dp else 18.dp),
                        onItemClick = { index, item ->
                            if (uiState.isSelectionMode) onToggleSelect(item.stableKey)
                            else onOpenViewer(items, index, "Private Vault")
                        },
                        onItemLongClick = { item -> onToggleSelect(item.stableKey) }
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isSelectionMode && selectedItems.isNotEmpty(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        tonalElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onShareSelected(selectedItems) }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share))
                            }
                            IconButton(onClick = { onUnhideSelected(selectedItems) }) {
                                Icon(Icons.Outlined.LockOpen, contentDescription = stringResource(R.string.action_unhide))
                            }
                            IconButton(onClick = { onDeleteSelected(selectedItems) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
