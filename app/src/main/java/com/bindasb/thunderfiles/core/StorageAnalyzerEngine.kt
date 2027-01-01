package com.bindasb.thunderfiles.core

import android.os.Environment
import android.os.StatFs
import com.bindasb.thunderfiles.model.FileCategory
import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class StorageAnalyzerEngine {

    suspend fun analyzeStorage(): StorageStats = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val statFs = StatFs(root.path)
        val totalBytes = statFs.totalBytes
        val freeBytes = statFs.availableBytes
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val categorySizes = mutableMapOf<FileCategory, Long>()
        val largeFiles = mutableListOf<FileItem>()
        val emptyFolders = mutableListOf<FileItem>()
        val sizeBuckets = mutableMapOf<Long, MutableList<FileItem>>()

        root.walkTopDown()
            .maxDepth(7)
            .onEnter { !it.name.startsWith(".") && it.name != "Android" }
            .forEach { file ->
                if (file.isDirectory) {
                    if (file.absolutePath != root.absolutePath && (file.list()?.isEmpty() == true)) {
                        emptyFolders.add(
                            FileItem(
                                path = file.absolutePath,
                                name = file.name,
                                isDirectory = true,
                                size = 0L,
                                lastModified = file.lastModified()
                            )
                        )
                    }
                } else {
                    val size = file.length()
                    val item = FileItem(
                        path = file.absolutePath,
                        name = file.name,
                        isDirectory = false,
                        size = size,
                        lastModified = file.lastModified()
                    )
                    categorySizes[item.category] = (categorySizes[item.category] ?: 0L) + size
                    if (size >= 50L * 1024L * 1024L) {
                        largeFiles.add(item)
                    }
                    if (size in 10_240L..(100L * 1024L * 1024L)) {
                        sizeBuckets.getOrPut(size) { mutableListOf() }.add(item)
                    }
                }
            }

        // SHA-256 duplicate grouping on same-size files
        val duplicates = mutableListOf<List<FileItem>>()
        sizeBuckets.values.filter { it.size > 1 }.take(40).forEach { bucket ->
            val byHash = bucket.groupBy { quickHash(File(it.path)) }
            byHash.values.filter { it.size > 1 }.forEach { duplicates.add(it) }
        }

        StorageStats(
            totalBytes = totalBytes,
            freeBytes = freeBytes,
            usedBytes = usedBytes,
            categoryBreakdown = categorySizes,
            largeFiles = largeFiles.sortedByDescending { it.size }.take(50),
            duplicateGroups = duplicates.take(25),
            emptyFolders = emptyFolders.take(50),
            isScanning = false
        )
    }

    private fun quickHash(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                val read = input.read(buf)
                if (read > 0) md.update(buf, 0, read)
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault(file.absolutePath)
    }
}
