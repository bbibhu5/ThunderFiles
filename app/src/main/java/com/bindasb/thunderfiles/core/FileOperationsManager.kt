package com.bindasb.thunderfiles.core

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.bindasb.thunderfiles.model.FileCategory
import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.SortBy
import com.bindasb.thunderfiles.model.TrashEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

class FileOperationsManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val internalStoragePath: String
        get() = Environment.getExternalStorageDirectory().absolutePath

    private val trashDir: File
        get() = File(internalStoragePath, ".ThunderTrash").apply { if (!exists()) mkdirs() }

    private val trashMetaFile: File
        get() = File(trashDir, "index.json")

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortBy: SortBy,
        ascending: Boolean
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) {
                throw IllegalStateException("Directory unavailable: $path")
            }
            val raw = dir.listFiles()?.toList() ?: emptyList()
            val items = raw
                .filter { showHidden || !it.name.startsWith(".") }
                .map { file ->
                    FileItem(
                        path = file.absolutePath,
                        name = file.name,
                        isDirectory = file.isDirectory,
                        size = if (file.isDirectory) 0L else file.length(),
                        lastModified = file.lastModified(),
                        childCount = if (file.isDirectory) (file.list()?.size ?: 0) else 0,
                        isHidden = file.isHidden || file.name.startsWith(".")
                    )
                }
            sortItems(items, sortBy, ascending)
        }
    }

    fun sortItems(items: List<FileItem>, sortBy: SortBy, ascending: Boolean): List<FileItem> {
        val comparator = Comparator<FileItem> { a, b ->
            if (a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val cmp = when (sortBy) {
                SortBy.NAME -> a.name.lowercase().compareTo(b.name.lowercase())
                SortBy.SIZE -> a.size.compareTo(b.size)
                SortBy.DATE -> a.lastModified.compareTo(b.lastModified)
                SortBy.TYPE -> a.extension.compareTo(b.extension)
            }
            if (ascending) cmp else -cmp
        }
        return items.sortedWith(comparator)
    }

    suspend fun createFolder(parentPath: String, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(parentPath, name.trim())
            if (target.exists()) throw IllegalStateException("Folder already exists")
            if (!target.mkdirs()) throw IllegalStateException("Could not create folder")
            target
        }
    }

    suspend fun createFile(parentPath: String, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(parentPath, name.trim())
            if (target.exists()) throw IllegalStateException("File already exists")
            if (!target.createNewFile()) throw IllegalStateException("Could not create file")
            target
        }
    }

    suspend fun rename(path: String, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            val dst = File(src.parentFile, newName.trim())
            if (dst.exists()) throw IllegalStateException("A file with that name already exists")
            if (!src.renameTo(dst)) throw IllegalStateException("Rename failed")
            dst
        }
    }

    suspend fun batchRename(
        items: List<FileItem>,
        prefix: String,
        suffix: String,
        findText: String,
        replaceText: String,
        addSequence: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            items.forEachIndexed { index, item ->
                val src = File(item.path)
                val baseName = if (item.isDirectory) item.name else src.nameWithoutExtension
                val ext = if (item.isDirectory || item.extension.isEmpty()) "" else ".${item.extension}"
                var updated = baseName
                if (findText.isNotEmpty()) {
                    updated = updated.replace(findText, replaceText)
                }
                val seq = if (addSequence) "_%03d".format(index + 1) else ""
                val finalName = "$prefix$updated$suffix$seq$ext"
                val dst = File(src.parentFile, finalName)
                if (!dst.exists() && src.renameTo(dst)) {
                    count++
                }
            }
            count
        }
    }

    suspend fun copyOrMove(
        items: List<FileItem>,
        destinationDir: String,
        isMove: Boolean,
        onProgress: (String, Int, Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dstDir = File(destinationDir)
            if (!dstDir.exists()) dstDir.mkdirs()
            var done = 0
            items.forEachIndexed { idx, item ->
                onProgress(item.name, idx + 1, items.size)
                val src = File(item.path)
                val dst = resolveUniqueTarget(dstDir, src.name)
                if (isMove) {
                    if (!src.renameTo(dst)) {
                        src.copyRecursively(dst, overwrite = true)
                        src.deleteRecursively()
                    }
                } else {
                    src.copyRecursively(dst, overwrite = true)
                }
                done++
            }
            done
        }
    }

    private fun resolveUniqueTarget(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($counter)$ext")
            counter++
        }
        return candidate
    }

    suspend fun deleteItems(items: List<FileItem>, moveToTrash: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            if (moveToTrash) {
                val entries = getTrashEntries().toMutableList()
                items.forEach { item ->
                    val src = File(item.path)
                    if (src.exists()) {
                        val id = UUID.randomUUID().toString()
                        val dst = File(trashDir, "${id}_${src.name}")
                        val moved = src.renameTo(dst) || run {
                            src.copyRecursively(dst, overwrite = true)
                            src.deleteRecursively()
                        }
                        if (moved) {
                            entries.add(
                                TrashEntry(
                                    id = id,
                                    originalPath = item.path,
                                    trashPath = dst.absolutePath,
                                    name = item.name,
                                    size = item.size,
                                    deletedAt = System.currentTimeMillis()
                                )
                            )
                            count++
                        }
                    }
                }
                saveTrashEntries(entries)
            } else {
                items.forEach { item ->
                    if (File(item.path).deleteRecursively()) count++
                }
            }
            count
        }
    }

    fun getTrashEntries(): List<TrashEntry> {
        if (!trashMetaFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<TrashEntry>>(trashMetaFile.readText())
        }.getOrDefault(emptyList())
    }

    private fun saveTrashEntries(entries: List<TrashEntry>) {
        trashMetaFile.writeText(json.encodeToString(entries))
    }

    suspend fun restoreTrashEntry(entry: TrashEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(entry.trashPath)
            val dst = File(entry.originalPath)
            dst.parentFile?.mkdirs()
            if (src.exists()) {
                if (!src.renameTo(dst)) {
                    src.copyRecursively(dst, overwrite = true)
                    src.deleteRecursively()
                }
            }
            val updated = getTrashEntries().filterNot { it.id == entry.id }
            saveTrashEntries(updated)
        }
    }

    suspend fun emptyTrash(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            trashDir.listFiles()?.forEach { it.deleteRecursively() }
            saveTrashEntries(emptyList())
        }
    }

    suspend fun searchFiles(
        rootPath: String,
        query: String,
        categoryFilter: FileCategory? = null
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty() && categoryFilter == null) return@withContext emptyList()
        val results = mutableListOf<FileItem>()
        val root = File(rootPath)
        root.walkTopDown()
            .maxDepth(8)
            .onEnter { !it.name.startsWith(".") && it.name != "Android" }
            .forEach { file ->
                if (results.size >= 300) return@forEach
                val item = FileItem(
                    path = file.absolutePath,
                    name = file.name,
                    isDirectory = file.isDirectory,
                    size = if (file.isDirectory) 0L else file.length(),
                    lastModified = file.lastModified()
                )
                val matchesQuery = q.isEmpty() || item.name.lowercase().contains(q)
                val matchesCat = categoryFilter == null || item.category == categoryFilter
                if (matchesQuery && matchesCat && file.absolutePath != rootPath) {
                    results.add(item)
                }
            }
        results
    }

    suspend fun computeChecksums(path: String): Map<String, String> = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists() || file.isDirectory) return@withContext emptyMap()
        val algos = listOf("MD5", "SHA-1", "SHA-256")
        val digests = algos.associateWith { MessageDigest.getInstance(it) }
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(16 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                digests.values.forEach { it.update(buf, 0, read) }
            }
        }
        digests.mapValues { (_, md) ->
            md.digest().joinToString("") { "%02x".format(it) }
        }
    }

    fun shareFiles(items: List<FileItem>) {
        val uris = ArrayList(items.filter { !it.isDirectory }.map {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(it.path))
        })
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = getMimeType(items.first().name)
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share via Thunder Files").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun openExternal(path: String) {
        val file = File(path)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, getMimeType(file.name))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open with").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun getMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }
}
