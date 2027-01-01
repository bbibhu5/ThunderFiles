package com.bindasb.thunderfiles.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.model.ClipboardAction
import com.bindasb.thunderfiles.model.FileCategory
import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.PaneState
import com.bindasb.thunderfiles.model.ViewMode
import com.bindasb.thunderfiles.ui.components.ArchivePasswordDialog
import com.bindasb.thunderfiles.ui.components.BatchRenameDialog
import com.bindasb.thunderfiles.ui.components.BreadcrumbBar
import com.bindasb.thunderfiles.ui.components.CreateItemDialog
import com.bindasb.thunderfiles.ui.components.ExpressiveFileGridCard
import com.bindasb.thunderfiles.ui.components.ExpressiveFileRow
import com.bindasb.thunderfiles.ui.components.PropertiesDialog
import com.bindasb.thunderfiles.ui.theme.expressiveHeroGradient
import com.bindasb.thunderfiles.viewmodel.ThunderViewModel

@Composable
fun ExplorerScreen(
    vm: ThunderViewModel,
    onOpenDrawer: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val paneA by vm.paneA.collectAsState()
    val paneB by vm.paneB.collectAsState()
    val activePaneId by vm.activePaneId.collectAsState()
    val clipboard by vm.clipboard.collectAsState()
    val progress by vm.progress.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()
    val searchResults by vm.searchResults.collectAsState()

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val showSideBySide = isLandscape && settings.dualPaneEnabled

    var showSearch by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBatchRename by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var vaultTarget by remember { mutableStateOf<FileItem?>(null) }
    var propsTarget by remember { mutableStateOf<FileItem?>(null) }

    val activePane = if (activePaneId == 0) paneA else paneB

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Expressive Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(expressiveHeroGradient(settings.accent))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thunder Files",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (activePane.isRootMode) "Root Explorer (/)"
                            else activePane.activeRemote?.name ?: "Dual-Pane • ${activePane.files.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = { showSearch = !showSearch; if (!showSearch) vm.updateSearch("") }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White)
                    }
                    IconButton(onClick = {
                        val nextMode = when (activePane.viewMode) {
                            ViewMode.LIST -> ViewMode.GRID
                            ViewMode.GRID -> ViewMode.COMPACT
                            ViewMode.COMPACT -> ViewMode.LIST
                        }
                        vm.setViewMode(nextMode, activePaneId)
                    }) {
                        Icon(
                            if (activePane.viewMode == ViewMode.GRID) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle View",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        vm.toggleBookmark(activePane.currentPath)
                        vm.postMessage("Bookmark updated")
                    }) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Bookmark", tint = Color.White)
                    }
                }
            }

            // Dual-Pane Pill Switcher (Portrait)
            if (settings.dualPaneEnabled && !showSideBySide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PanePillButton(
                        label = "Pane A • ${paneA.currentPath.substringAfterLast('/').ifEmpty { "Root" }}",
                        selected = activePaneId == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.setActivePane(0) }
                    )
                    PanePillButton(
                        label = "Pane B • ${paneB.currentPath.substringAfterLast('/').ifEmpty { "Root" }}",
                        selected = activePaneId == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.setActivePane(1) }
                    )
                }
            }

            // Global Search Bar
            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { vm.updateSearch(it) },
                    placeholder = { Text("Search across storage...") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Operation Progress Banner
            progress?.let { op ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${op.title}: ${op.currentFile} (${op.completedCount}/${op.totalCount})", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (op.totalCount > 0) op.completedCount.toFloat() / op.totalCount else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Multi-Select Action Bar
            AnimatedVisibility(visible = activePane.selectedPaths.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.selectAll(activePaneId) }) {
                            Icon(Icons.Rounded.SelectAll, "Select All")
                        }
                        IconButton(onClick = { vm.copyToClipboard(ClipboardAction.COPY, activePaneId) }) {
                            Icon(Icons.Rounded.ContentCopy, "Copy")
                        }
                        IconButton(onClick = { vm.copyToClipboard(ClipboardAction.MOVE, activePaneId) }) {
                            Icon(Icons.Rounded.ContentCut, "Move")
                        }
                        if (settings.dualPaneEnabled) {
                            IconButton(onClick = { vm.transferToOtherPane(isMove = false, fromPaneId = activePaneId) }) {
                                Icon(Icons.Rounded.SwapHoriz, "Copy to Other Pane")
                            }
                        }
                        IconButton(onClick = { showBatchRename = true }) {
                            Icon(Icons.Rounded.DriveFileRenameOutline, "Batch Rename")
                        }
                        IconButton(onClick = { showZipDialog = true }) {
                            Icon(Icons.Rounded.Archive, "Compress ZIP")
                        }
                        IconButton(onClick = {
                            vaultTarget = vm.selectedItems(activePaneId).firstOrNull { !it.isDirectory }
                        }) {
                            Icon(Icons.Rounded.Lock, "Encrypt/Decrypt")
                        }
                        IconButton(onClick = {
                            propsTarget = vm.selectedItems(activePaneId).firstOrNull()
                        }) {
                            Icon(Icons.Rounded.Info, "Properties")
                        }
                        IconButton(onClick = { vm.fileOps.shareFiles(vm.selectedItems(activePaneId)) }) {
                            Icon(Icons.Rounded.Share, "Share")
                        }
                        IconButton(onClick = { vm.deleteSelected(paneId = activePaneId) }) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Clipboard Paste Bar
            AnimatedVisibility(visible = clipboard.items.isNotEmpty()) {
                Surface(
                    onClick = { vm.pasteClipboard(activePaneId) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Paste ${clipboard.items.size} item(s) here",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Main Content: Search Results OR Dual/Single Pane
            if (showSearch && searchQuery.isNotBlank()) {
                LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                    items(searchResults, key = { it.path }) { item ->
                        ExpressiveFileRow(
                            item = item,
                            selected = false,
                            onClick = { handleItemClick(vm, item, activePaneId) },
                            onLongClick = { propsTarget = item }
                        )
                    }
                }
            } else if (showSideBySide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    PaneListContent(
                        pane = paneA,
                        isActive = activePaneId == 0,
                        vm = vm,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PaneListContent(
                        pane = paneB,
                        isActive = activePaneId == 1,
                        vm = vm,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                PaneListContent(
                    pane = activePane,
                    isActive = true,
                    vm = vm,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Expressive Floating Action Button
        FloatingActionButton(
            onClick = { showCreateDialog = true },
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 96.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create New")
        }
    }

    if (showCreateDialog) {
        CreateItemDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, isFolder ->
                showCreateDialog = false
                vm.createNew(name, isFolder, activePaneId)
            }
        )
    }

    if (showBatchRename) {
        BatchRenameDialog(
            count = activePane.selectedPaths.size,
            onDismiss = { showBatchRename = false },
            onConfirm = { p, s, f, r, seq ->
                showBatchRename = false
                vm.batchRenameSelected(p, s, f, r, seq, activePaneId)
            }
        )
    }

    if (showZipDialog) {
        ArchivePasswordDialog(
            title = "Create ZIP Archive",
            onDismiss = { showZipDialog = false },
            onConfirm = { name, pass ->
                showZipDialog = false
                vm.compressSelected(name, pass, activePaneId)
            }
        )
    }

    vaultTarget?.let { target ->
        val isDecrypt = target.extension == "tfe"
        ArchivePasswordDialog(
            title = if (isDecrypt) "Decrypt Vault File (.tfe)" else "Encrypt with AES-256 Vault",
            showNameField = false,
            onDismiss = { vaultTarget = null },
            onConfirm = { _, pass ->
                vaultTarget = null
                if (pass.isNotBlank()) {
                    if (isDecrypt) vm.decryptItem(target, pass, activePaneId)
                    else vm.encryptItem(target, pass, activePaneId)
                }
            }
        )
    }

    propsTarget?.let { target ->
        PropertiesDialog(
            item = target,
            computeChecksums = { vm.fileOps.computeChecksums(it) },
            onDismiss = { propsTarget = null }
        )
    }
}

@Composable
private fun PanePillButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun PaneListContent(
    pane: PaneState,
    isActive: Boolean,
    vm: ThunderViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        BreadcrumbBar(
            path = pane.currentPath,
            onSegmentClick = { target ->
                vm.setActivePane(pane.id)
                vm.navigateTo(target, pane.id, pane.isRootMode)
            }
        )
        if (pane.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (pane.error != null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(pane.error, color = MaterialTheme.colorScheme.error)
            }
        } else if (pane.viewMode == ViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(116.dp),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 110.dp)
            ) {
                items(pane.files, key = { it.path }) { item ->
                    ExpressiveFileGridCard(
                        item = item,
                        selected = item.path in pane.selectedPaths,
                        onClick = {
                            vm.setActivePane(pane.id)
                            if (pane.selectedPaths.isNotEmpty()) vm.toggleSelection(item.path, pane.id)
                            else handleItemClick(vm, item, pane.id)
                        },
                        onLongClick = {
                            vm.setActivePane(pane.id)
                            vm.toggleSelection(item.path, pane.id)
                        }
                    )
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                items(pane.files, key = { it.path }) { item ->
                    ExpressiveFileRow(
                        item = item,
                        selected = item.path in pane.selectedPaths,
                        compact = pane.viewMode == ViewMode.COMPACT,
                        onClick = {
                            vm.setActivePane(pane.id)
                            if (pane.selectedPaths.isNotEmpty()) vm.toggleSelection(item.path, pane.id)
                            else handleItemClick(vm, item, pane.id)
                        },
                        onLongClick = {
                            vm.setActivePane(pane.id)
                            vm.toggleSelection(item.path, pane.id)
                        }
                    )
                }
            }
        }
    }
}

private fun handleItemClick(vm: ThunderViewModel, item: FileItem, paneId: Int) {
    when {
        item.isDirectory -> vm.navigateTo(item.path, paneId, item.isRootEntry)
        item.category == FileCategory.ARCHIVE && item.extension in setOf("zip", "jar") -> {
            vm.openArchive(item.path, paneId)
        }
        item.category == FileCategory.APK -> vm.appManager.installApk(item.path)
        item.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO, FileCategory.CODE) ||
            item.extension in setOf("txt", "md", "pdf", "log", "json", "xml") -> {
            vm.openViewer(item)
        }
        else -> vm.fileOps.openExternal(item.path)
    }
}
