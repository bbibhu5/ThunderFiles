package com.bindasb.thunderfiles.core

import com.bindasb.thunderfiles.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ArchiveManager {

    suspend fun listArchiveEntries(archivePath: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(archivePath)
            if (archivePath.endsWith(".zip", true) || archivePath.endsWith(".apk", true) || archivePath.endsWith(".jar", true)) {
                val zip = ZipFile(file)
                zip.fileHeaders.map { header ->
                    FileItem(
                        path = "$archivePath!/${header.fileName}",
                        name = header.fileName.trimEnd('/'),
                        isDirectory = header.isDirectory,
                        size = header.uncompressedSize,
                        lastModified = header.lastModifiedTimeEpoch
                    )
                }
            } else {
                emptyList()
            }
        }
    }

    suspend fun createZip(
        items: List<FileItem>,
        outputZipPath: String,
        password: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(outputZipPath)
            val zip = if (!password.isNullOrEmpty()) {
                ZipFile(outFile, password.toCharArray())
            } else {
                ZipFile(outFile)
            }
            val params = ZipParameters().apply {
                compressionLevel = CompressionLevel.NORMAL
                if (!password.isNullOrEmpty()) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
            }
            items.forEach { item ->
                val f = File(item.path)
                if (f.isDirectory) {
                    zip.addFolder(f, params)
                } else {
                    zip.addFile(f, params)
                }
            }
            outFile
        }
    }

    suspend fun extractArchive(
        archivePath: String,
        destinationDir: String,
        password: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(destinationDir).apply { if (!exists()) mkdirs() }
            val lower = archivePath.lowercase()
            when {
                lower.endsWith(".zip") || lower.endsWith(".apk") || lower.endsWith(".jar") -> {
                    val zip = if (!password.isNullOrEmpty()) {
                        ZipFile(archivePath, password.toCharArray())
                    } else {
                        ZipFile(archivePath)
                    }
                    zip.extractAll(dest.absolutePath)
                }
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    FileInputStream(archivePath).use { fis ->
                        BufferedInputStream(fis).use { bis ->
                            GzipCompressorInputStream(bis).use { gzis ->
                                TarArchiveInputStream(gzis).use { tis ->
                                    extractTarStream(tis, dest)
                                }
                            }
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    FileInputStream(archivePath).use { fis ->
                        TarArchiveInputStream(BufferedInputStream(fis)).use { tis ->
                            extractTarStream(tis, dest)
                        }
                    }
                }
                else -> throw UnsupportedOperationException("Unsupported archive format")
            }
            dest
        }
    }

    private fun extractTarStream(tis: TarArchiveInputStream, dest: File) {
        var entry = tis.nextEntry
        while (entry != null) {
            val outFile = File(dest, entry.name)
            if (entry.isDirectory) {
                outFile.mkdirs()
            } else {
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos -> tis.copyTo(fos) }
            }
            entry = tis.nextEntry
        }
    }
}
