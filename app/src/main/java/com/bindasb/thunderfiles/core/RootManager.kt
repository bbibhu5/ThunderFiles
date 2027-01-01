package com.bindasb.thunderfiles.core

import com.bindasb.thunderfiles.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class RootManager {

    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val out = BufferedReader(InputStreamReader(proc.inputStream)).readText()
            proc.waitFor()
            out.contains("uid=0")
        }.getOrDefault(false)
    }

    suspend fun listRootDirectory(path: String, showHidden: Boolean): Result<List<FileItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safePath = path.replace("'", "'\\''")
                val flag = if (showHidden) "-la" else "-l"
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "ls $flag '$safePath'"))
                val lines = BufferedReader(InputStreamReader(proc.inputStream)).readLines()
                proc.waitFor()
                val items = mutableListOf<FileItem>()
                for (line in lines) {
                    if (line.startsWith("total") || line.isBlank()) continue
                    val parts = line.trim().split(Regex("\\s+"), limit = 8)
                    if (parts.size < 8) continue
                    val perms = parts[0]
                    val size = parts[4].toLongOrNull() ?: 0L
                    val rawName = parts[7]
                    val name = rawName.substringBefore(" -> ")
                    if (name == "." || name == "..") continue
                    val isDir = perms.startsWith("d") || perms.startsWith("l")
                    val fullPath = if (path == "/") "/$name" else "${path.trimEnd('/')}/$name"
                    items.add(
                        FileItem(
                            path = fullPath,
                            name = name,
                            isDirectory = isDir,
                            size = if (isDir) 0L else size,
                            lastModified = System.currentTimeMillis(),
                            permissions = perms,
                            isRootEntry = true
                        )
                    )
                }
                items.sortedWith(compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.lowercase() })
            }
        }

    suspend fun chmod(path: String, octal: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safePath = path.replace("'", "'\\''")
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "chmod $octal '$safePath'"))
            if (proc.waitFor() != 0) throw IllegalStateException("chmod failed")
        }
    }

    suspend fun remountReadWrite(mountPoint: String = "/system"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "mount -o rw,remount $mountPoint"))
            if (proc.waitFor() != 0) throw IllegalStateException("Remount R/W failed")
        }
    }

    suspend fun rootDelete(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safePath = path.replace("'", "'\\''")
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "rm -rf '$safePath'"))
            if (proc.waitFor() != 0) throw IllegalStateException("Root delete failed")
        }
    }
}
