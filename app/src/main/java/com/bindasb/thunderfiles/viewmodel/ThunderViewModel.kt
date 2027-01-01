package com.bindasb.thunderfiles.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bindasb.thunderfiles.core.AppManagerEngine
import com.bindasb.thunderfiles.core.ArchiveManager
import com.bindasb.thunderfiles.core.EncryptionManager
import com.bindasb.thunderfiles.core.FileOperationsManager
import com.bindasb.thunderfiles.core.NetworkManager
import com.bindasb.thunderfiles.core.PreferencesManager
import com.bindasb.thunderfiles.core.RootManager
import com.bindasb.thunderfiles.core.StorageAnalyzerEngine
import com.bindasb.thunderfiles.model.AppSettings
import com.bindasb.thunderfiles.model.ClipboardAction
import com.bindasb.thunderfiles.model.ClipboardState
import com.bindasb.thunderfiles.model.FileCategory
import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.InstalledAppInfo
import com.bindasb.thunderfiles.model.OperationProgress
import com.bindasb.thunderfiles.model.PaneState
import com.bindasb.thunderfiles.model.RemoteConnection
import com.bindasb.thunderfiles.model.SortBy
import com.bindasb.thunderfiles.model.StorageStats
import com.bindasb.thunderfiles.model.TrashEntry
import com.bindasb.thunderfiles.model.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class ThunderViewModel(application: Application) : AndroidViewModel(application) {

    val fileOps = FileOperationsManager(application)
    val rootManager = RootManager()
    val archiveManager = ArchiveManager()
    val encryptionManager = EncryptionManager()
    val networkManager = NetworkManager()
    val storageAnalyzer = StorageAnalyzerEngine()
    val appManager = AppManagerEngine(application)
    val prefs = PreferencesManager(application)

    val settings: StateFlow<AppSettings> = prefs.settingsFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, AppSettings()
    )
    val bookmarks: StateFlow<Set<String>> = prefs.bookmarksFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptySet()
    )
    val connections: StateFlow<List<RemoteConnection>> = prefs.connectionsFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    private val _paneA = MutableStateFlow(PaneState(id = 0, currentPath = fileOps.internalStoragePath))
    val paneA: StateFlow<PaneState> = _paneA.asStateFlow()

    private val _paneB = MutableStateFlow(
        PaneState(id = 1, currentPath = File(fileOps.internalStoragePath, "Download").let {
            if (it.exists()) it.absolutePath else fileOps.internalStoragePath
        })
    )
    val paneB: StateFlow<PaneState> = _paneB.asStateFlow()

    private val _activePaneId = MutableStateFlow(0)
    val activePaneId: StateFlow<Int> = _activePaneId.asStateFlow()

    private val _clipboard = MutableStateFlow(ClipboardState())
    val clipboard: StateFlow<ClipboardState> = _clipboard.asStateFlow()

    private val _progress = MutableStateFlow<OperationProgress?>(null)
    val progress: StateFlow<OperationProgress?> = _progress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileItem>>(emptyList())
    val searchResults: StateFlow<List<FileItem>> = _searchResults.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _trashEntries = MutableStateFlow<List<TrashEntry>>(emptyList())
    val trashEntries: StateFlow<List<TrashEntry>> = _trashEntries.asStateFlow()

    private val _ftpServerUrl = MutableStateFlow<String?>(null)
    val ftpServerUrl: StateFlow<String?> = _ftpServerUrl.asStateFlow()

    private val _rootAvailable = MutableStateFlow(false)
    val rootAvailable: StateFlow<Boolean> = _rootAvailable.asStateFlow()

    private val _viewerFile = MutableStateFlow<FileItem?>(null)
    val viewerFile: StateFlow<FileItem?> = _viewerFile.asStateFlow()

    init {
        refreshPane(0)
        refreshPane(1)
        refreshTrash()
        viewModelScope.launch {
            _rootAvailable.value = rootManager.isRootAvailable()
        }
    }

    private fun paneFlow(id: Int): MutableStateFlow<PaneState> = if (id == 0) _paneA else _paneB

    fun currentPaneState(id: Int = _activePaneId.value): PaneState = paneFlow(id).value

    fun setActivePane(id: Int) {
        _activePaneId.value = id
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun openViewer(item: FileItem?) {
        _viewerFile.value = item
    }

    fun refreshPane(paneId: Int = _activePaneId.value) {
        val flow = paneFlow(paneId)
        val state = flow.value
        viewModelScope.launch {
            flow.update { it.copy(isLoading = true, error = null) }
            val result = when {
                state.activeRemote != null -> {
                    networkManager.listRemoteDirectory(state.activeRemote, state.currentPath)
                }
                state.activeArchivePath != null -> {
                    archiveManager.listArchiveEntries(state.activeArchivePath)
                }
                state.isRootMode -> {
                    rootManager.listRootDirectory(state.currentPath, settings.value.showHiddenFiles)
                }
                else -> {
                    fileOps.listDirectory(
                        path = state.currentPath,
                        showHidden = settings.value.showHiddenFiles,
                        sortBy = state.sortBy,
                        ascending = state.ascending
                    )
                }
            }
            result.onSuccess { list ->
                flow.update {
                    it.copy(files = list, isLoading = false, selectedPaths = emptySet(), error = null)
                }
            }.onFailure { err ->
                flow.update {
                    it.copy(isLoading = false, error = err.message ?: "Unable to read directory")
                }
            }
        }
    }

    fun navigateTo(path: String, paneId: Int = _activePaneId.value, rootMode: Boolean = false) {
        paneFlow(paneId).update {
            it.copy(
                currentPath = path,
                isRootMode = rootMode,
                activeRemote = null,
                activeArchivePath = null,
                selectedPaths = emptySet()
            )
        }
        refreshPane(paneId)
    }

    fun openArchive(archivePath: String, paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update {
            it.copy(activeArchivePath = archivePath, selectedPaths = emptySet())
        }
        refreshPane(paneId)
    }

    fun connectRemote(conn: RemoteConnection, paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update {
            it.copy(
                currentPath = conn.shareOrPath.ifBlank { "/" },
                activeRemote = conn,
                activeArchivePath = null,
                isRootMode = false,
                selectedPaths = emptySet()
            )
        }
        refreshPane(paneId)
    }

    fun navigateUp(paneId: Int = _activePaneId.value): Boolean {
        val state = paneFlow(paneId).value
        if (state.activeArchivePath != null) {
            paneFlow(paneId).update { it.copy(activeArchivePath = null) }
            refreshPane(paneId)
            return true
        }
        if (state.activeRemote != null) {
            val parent = state.currentPath.trimEnd('/').substringBeforeLast('/', "")
            if (parent.isEmpty() && state.currentPath == "/") {
                navigateTo(fileOps.internalStoragePath, paneId)
            } else {
                paneFlow(paneId).update { it.copy(currentPath = parent.ifEmpty { "/" }) }
                refreshPane(paneId)
            }
            return true
        }
        val current = File(state.currentPath)
        val parent = current.parentFile ?: return false
        if (!state.isRootMode && state.currentPath == fileOps.internalStoragePath) {
            return false
        }
        navigateTo(parent.absolutePath, paneId, state.isRootMode)
        return true
    }

    fun toggleSelection(path: String, paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update { state ->
            val next = state.selectedPaths.toMutableSet()
            if (next.contains(path)) next.remove(path) else next.add(path)
            state.copy(selectedPaths = next)
        }
    }

    fun selectAll(paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update { state ->
            val all = state.files.map { it.path }.toSet()
            state.copy(selectedPaths = if (state.selectedPaths.size == all.size) emptySet() else all)
        }
    }

    fun clearSelection(paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update { it.copy(selectedPaths = emptySet()) }
    }

    fun setSort(sortBy: SortBy, ascending: Boolean, paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update { it.copy(sortBy = sortBy, ascending = ascending) }
        refreshPane(paneId)
    }

    fun setViewMode(mode: ViewMode, paneId: Int = _activePaneId.value) {
        paneFlow(paneId).update { it.copy(viewMode = mode) }
    }

    fun selectedItems(paneId: Int = _activePaneId.value): List<FileItem> {
        val state = paneFlow(paneId).value
        return state.files.filter { it.path in state.selectedPaths }
    }

    fun copyToClipboard(action: ClipboardAction, paneId: Int = _activePaneId.value) {
        val items = selectedItems(paneId)
        if (items.isEmpty()) return
        _clipboard.value = ClipboardState(items = items, action = action)
        clearSelection(paneId)
        postMessage("${items.size} item(s) ready to ${if (action == ClipboardAction.COPY) "copy" else "move"}")
    }

    fun pasteClipboard(targetPaneId: Int = _activePaneId.value) {
        val clip = _clipboard.value
        if (clip.items.isEmpty()) return
        val dest = paneFlow(targetPaneId).value.currentPath
        executeCopyOrMove(clip.items, dest, clip.action == ClipboardAction.MOVE)
        if (clip.action == ClipboardAction.MOVE) {
            _clipboard.value = ClipboardState()
        }
    }

    /**
     * Solid Explorer signature feature: One-tap Copy or Move directly to the opposite pane.
     */
    fun transferToOtherPane(isMove: Boolean, fromPaneId: Int = _activePaneId.value) {
        val items = selectedItems(fromPaneId)
        if (items.isEmpty()) return
        val targetPaneId = if (fromPaneId == 0) 1 else 0
        val dest = paneFlow(targetPaneId).value.currentPath
        clearSelection(fromPaneId)
        executeCopyOrMove(items, dest, isMove)
    }

    private fun executeCopyOrMove(items: List<FileItem>, destDir: String, isMove: Boolean) {
        viewModelScope.launch {
            _progress.value = OperationProgress(
                title = if (isMove) "Moving files" else "Copying files",
                currentFile = items.first().name,
                completedCount = 0,
                totalCount = items.size
            )
            fileOps.copyOrMove(items, destDir, isMove) { name, done, total ->
                _progress.value = OperationProgress(
                    title = if (isMove) "Moving files" else "Copying files",
                    currentFile = name,
                    completedCount = done,
                    totalCount = total
                )
            }.onSuccess { count ->
                postMessage("${if (isMove) "Moved" else "Copied"} $count item(s)")
                refreshPane(0)
                refreshPane(1)
            }.onFailure { err ->
                postMessage("Transfer failed: ${err.message}")
            }
            _progress.value = null
        }
    }

    fun createNew(name: String, isFolder: Boolean, paneId: Int = _activePaneId.value) {
        val parent = paneFlow(paneId).value.currentPath
        viewModelScope.launch {
            val res = if (isFolder) fileOps.createFolder(parent, name) else fileOps.createFile(parent, name)
            res.onSuccess {
                postMessage("Created ${it.name}")
                refreshPane(paneId)
            }.onFailure { postMessage(it.message ?: "Creation failed") }
        }
    }

    fun renameItem(item: FileItem, newName: String, paneId: Int = _activePaneId.value) {
        viewModelScope.launch {
            fileOps.rename(item.path, newName).onSuccess {
                postMessage("Renamed to ${it.name}")
                refreshPane(paneId)
            }.onFailure { postMessage(it.message ?: "Rename failed") }
        }
    }

    fun batchRenameSelected(
        prefix: String,
        suffix: String,
        findText: String,
        replaceText: String,
        addSequence: Boolean,
        paneId: Int = _activePaneId.value
    ) {
        val items = selectedItems(paneId)
        viewModelScope.launch {
            fileOps.batchRename(items, prefix, suffix, findText, replaceText, addSequence)
                .onSuccess { count ->
                    postMessage("Batch renamed $count item(s)")
                    clearSelection(paneId)
                    refreshPane(paneId)
                }
                .onFailure { postMessage(it.message ?: "Batch rename failed") }
        }
    }

    fun deleteSelected(permanent: Boolean = !settings.value.useRecycleBin, paneId: Int = _activePaneId.value) {
        val items = selectedItems(paneId)
        if (items.isEmpty()) return
        viewModelScope.launch {
            if (paneFlow(paneId).value.isRootMode) {
                items.forEach { rootManager.rootDelete(it.path) }
                postMessage("Deleted ${items.size} root item(s)")
            } else {
                fileOps.deleteItems(items, moveToTrash = !permanent)
                    .onSuccess { count ->
                        postMessage(if (permanent) "Permanently deleted $count item(s)" else "Moved $count item(s) to Recycle Bin")
                    }
                    .onFailure { postMessage(it.message ?: "Delete failed") }
            }
            clearSelection(paneId)
            refreshPane(0)
            refreshPane(1)
            refreshTrash()
        }
    }

    fun compressSelected(zipName: String, password: String?, paneId: Int = _activePaneId.value) {
        val items = selectedItems(paneId)
        val parent = paneFlow(paneId).value.currentPath
        val outPath = File(parent, if (zipName.endsWith(".zip", true)) zipName else "$zipName.zip").absolutePath
        viewModelScope.launch {
            archiveManager.createZip(items, outPath, password?.takeIf { it.isNotBlank() })
                .onSuccess {
                    postMessage("Created archive ${it.name}")
                    clearSelection(paneId)
                    refreshPane(paneId)
                }
                .onFailure { postMessage("Archive failed: ${it.message}") }
        }
    }

    fun extractArchive(item: FileItem, password: String? = null, paneId: Int = _activePaneId.value) {
        val destDir = File(File(item.path).parentFile, item.name.substringBeforeLast('.')).absolutePath
        viewModelScope.launch {
            archiveManager.extractArchive(item.path, destDir, password?.takeIf { it.isNotBlank() })
                .onSuccess {
                    postMessage("Extracted to ${it.name}")
                    refreshPane(paneId)
                }
                .onFailure { postMessage("Extract failed: ${it.message}") }
        }
    }

    fun encryptItem(item: FileItem, password: String, paneId: Int = _activePaneId.value) {
        viewModelScope.launch {
            encryptionManager.encryptFile(item.path, password)
                .onSuccess {
                    postMessage("Encrypted into ${it.name}")
                    refreshPane(paneId)
                }
                .onFailure { postMessage("Encryption failed: ${it.message}") }
        }
    }

    fun decryptItem(item: FileItem, password: String, paneId: Int = _activePaneId.value) {
        viewModelScope.launch {
            encryptionManager.decryptFile(item.path, password)
                .onSuccess {
                    postMessage("Decrypted to ${it.name}")
                    refreshPane(paneId)
                }
                .onFailure { postMessage("Decryption failed (wrong password?)") }
        }
    }

    fun chmodItem(item: FileItem, octal: String, paneId: Int = _activePaneId.value) {
        viewModelScope.launch {
            rootManager.chmod(item.path, octal)
                .onSuccess {
                    postMessage("Permissions set to $octal")
                    refreshPane(paneId)
                }
                .onFailure { postMessage(it.message ?: "chmod failed") }
        }
    }

    fun updateSearch(query: String, category: FileCategory? = null) {
        _searchQuery.value = query
        viewModelScope.launch {
            _searchResults.value = fileOps.searchFiles(fileOps.internalStoragePath, query, category)
        }
    }

    fun runStorageAnalysis() {
        viewModelScope.launch {
            _storageStats.update { it.copy(isScanning = true) }
            _storageStats.value = storageAnalyzer.analyzeStorage()
        }
    }

    fun loadInstalledApps(includeSystem: Boolean = false) {
        viewModelScope.launch {
            _installedApps.value = appManager.getInstalledApps(includeSystem)
        }
    }

    fun backupApk(app: InstalledAppInfo) {
        viewModelScope.launch {
            appManager.backupApk(app)
                .onSuccess { postMessage("APK saved to ThunderFiles/APK_Backups/${it.name}") }
                .onFailure { postMessage("Backup failed: ${it.message}") }
        }
    }

    fun toggleFtpServer(port: Int = 2121, user: String = "thunder", pass: String = "1234") {
        if (networkManager.isFtpServerRunning) {
            networkManager.stopFtpServer()
            _ftpServerUrl.value = null
            postMessage("Wi-Fi FTP Server stopped")
        } else {
            networkManager.startFtpServer(
                scope = viewModelScope,
                rootDir = File(fileOps.internalStoragePath),
                port = port,
                username = user,
                password = pass
            ).onSuccess { url ->
                _ftpServerUrl.value = url
                postMessage("FTP Server live at $url")
            }.onFailure { postMessage("FTP Server error: ${it.message}") }
        }
    }

    fun addConnection(conn: RemoteConnection) {
        viewModelScope.launch {
            val updated = connections.value.filterNot { it.id == conn.id } + conn
            prefs.saveConnections(updated)
            postMessage("Saved connection ${conn.name}")
        }
    }

    fun removeConnection(id: String) {
        viewModelScope.launch {
            prefs.saveConnections(connections.value.filterNot { it.id == id })
        }
    }

    fun toggleBookmark(path: String) {
        viewModelScope.launch {
            prefs.toggleBookmark(path)
        }
    }

    fun refreshTrash() {
        _trashEntries.value = fileOps.getTrashEntries()
    }

    fun restoreFromTrash(entry: TrashEntry) {
        viewModelScope.launch {
            fileOps.restoreTrashEntry(entry).onSuccess {
                postMessage("Restored ${entry.name}")
                refreshTrash()
                refreshPane(0)
                refreshPane(1)
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            fileOps.emptyTrash().onSuccess {
                postMessage("Recycle Bin emptied")
                refreshTrash()
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            prefs.updateSettings(transform)
            refreshPane(0)
            refreshPane(1)
        }
    }
}
