package com.bindasb.thunderfiles.model

import kotlinx.serialization.Serializable

enum class SortBy(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date Modified"),
    TYPE("Type")
}

enum class ViewMode(val label: String) {
    LIST("List"),
    COMPACT("Compact"),
    GRID("Grid")
}

enum class FileCategory(val label: String) {
    FOLDER("Folder"),
    IMAGE("Image"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENT("Document"),
    ARCHIVE("Archive"),
    APK("APK"),
    ENCRYPTED("Vault"),
    CODE("Code"),
    OTHER("File")
}

enum class ExpressiveAccent(val label: String) {
    THUNDER_PULSE("Thunder Pulse"),
    EMERALD_SURGE("Emerald Surge"),
    SUNSET_BLOOM("Sunset Bloom")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class RemoteProtocol(val label: String, val defaultPort: Int) {
    SMB("SMB / LAN", 445),
    FTP("FTP", 21),
    FTPS("FTPS", 990),
    SFTP("SFTP", 22),
    WEBDAV("WebDAV", 443)
}

enum class ClipboardAction {
    COPY,
    MOVE
}

data class FileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int = 0,
    val isHidden: Boolean = name.startsWith("."),
    val permissions: String = "",
    val isRootEntry: Boolean = false,
    val isRemote: Boolean = false
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    val category: FileCategory
        get() = when {
            isDirectory -> FileCategory.FOLDER
            extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg") -> FileCategory.IMAGE
            extension in setOf("mp4", "mkv", "webm", "avi", "mov", "3gp") -> FileCategory.VIDEO
            extension in setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus") -> FileCategory.AUDIO
            extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "rtf") -> FileCategory.DOCUMENT
            extension in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar") -> FileCategory.ARCHIVE
            extension in setOf("apk", "apkm", "xapk", "aab") -> FileCategory.APK
            extension in setOf("tfe", "sec", "enc") -> FileCategory.ENCRYPTED
            extension in setOf("kt", "java", "py", "js", "ts", "html", "css", "json", "xml", "yaml", "yml", "sh", "c", "cpp", "gradle") -> FileCategory.CODE
            else -> FileCategory.OTHER
        }
}

data class PaneState(
    val id: Int,
    val currentPath: String,
    val files: List<FileItem> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val sortBy: SortBy = SortBy.NAME,
    val ascending: Boolean = true,
    val viewMode: ViewMode = ViewMode.LIST,
    val isLoading: Boolean = false,
    val isRootMode: Boolean = false,
    val activeRemote: RemoteConnection? = null,
    val activeArchivePath: String? = null,
    val error: String? = null
)

data class ClipboardState(
    val items: List<FileItem> = emptyList(),
    val action: ClipboardAction = ClipboardAction.COPY
)

data class OperationProgress(
    val title: String,
    val currentFile: String,
    val completedCount: Int,
    val totalCount: Int,
    val isRunning: Boolean = true
)

@Serializable
data class RemoteConnection(
    val id: String,
    val name: String,
    val protocol: RemoteProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val username: String = "",
    val password: String = "",
    val shareOrPath: String = "/"
)

@Serializable
data class TrashEntry(
    val id: String,
    val originalPath: String,
    val trashPath: String,
    val name: String,
    val size: Long,
    val deletedAt: Long
)

data class StorageStats(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val categoryBreakdown: Map<FileCategory, Long> = emptyMap(),
    val largeFiles: List<FileItem> = emptyList(),
    val duplicateGroups: List<List<FileItem>> = emptyList(),
    val emptyFolders: List<FileItem> = emptyList(),
    val isScanning: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val apkPath: String,
    val apkSize: Long,
    val isSystemApp: Boolean
)

data class AppSettings(
    val useMonet: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledDark: Boolean = false,
    val accent: ExpressiveAccent = ExpressiveAccent.THUNDER_PULSE,
    val showHiddenFiles: Boolean = false,
    val dualPaneEnabled: Boolean = true,
    val rootEnabled: Boolean = false,
    val useRecycleBin: Boolean = true,
    val biometricVaultEnabled: Boolean = false
)
