package com.bindasb.thunderfiles.core

import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.RemoteConnection
import com.bindasb.thunderfiles.model.RemoteProtocol
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPSClient
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.Properties

class NetworkManager {

    private val httpClient = OkHttpClient()
    private var ftpServerSocket: ServerSocket? = null
    private var ftpServerJob: Job? = null

    val isFtpServerRunning: Boolean
        get() = ftpServerSocket != null && !(ftpServerSocket?.isClosed ?: true)

    fun getLocalIpAddress(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    /**
     * Lightweight built-in Wi-Fi FTP Server for instant LAN browsing & transfers.
     */
    fun startFtpServer(
        scope: CoroutineScope,
        rootDir: File,
        port: Int = 2121,
        username: String = "thunder",
        password: String = "1234"
    ): Result<String> = runCatching {
        stopFtpServer()
        val server = ServerSocket(port)
        ftpServerSocket = server
        ftpServerJob = scope.launch(Dispatchers.IO) {
            while (isActive && !server.isClosed) {
                runCatching {
                    val client = server.accept()
                    launch(Dispatchers.IO) {
                        client.use { sock ->
                            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                            val writer = PrintWriter(sock.getOutputStream(), true)
                            writer.println("220 Thunder Files FTP Server Ready")
                            var currentDir = rootDir
                            var authed = false
                            while (true) {
                                val line = reader.readLine() ?: break
                                val cmd = line.substringBefore(" ").uppercase()
                                val arg = line.substringAfter(" ", "").trim()
                                when (cmd) {
                                    "USER" -> writer.println("331 Password required for $arg")
                                    "PASS" -> {
                                        authed = (arg == password || password.isEmpty())
                                        writer.println(if (authed) "230 Logged in to Thunder Files" else "530 Login incorrect")
                                    }
                                    "SYST" -> writer.println("215 UNIX Type: L8")
                                    "PWD" -> writer.println("257 \"/${currentDir.relativeTo(rootDir).path}\" is current directory")
                                    "CWD" -> {
                                        val target = if (arg == "/") rootDir else File(currentDir, arg)
                                        if (target.exists() && target.isDirectory) {
                                            currentDir = target
                                            writer.println("250 Directory changed")
                                        } else {
                                            writer.println("550 Directory not found")
                                        }
                                    }
                                    "TYPE" -> writer.println("200 Type set to $arg")
                                    "NOOP" -> writer.println("200 OK")
                                    "QUIT" -> {
                                        writer.println("221 Goodbye from Thunder Files")
                                        break
                                    }
                                    else -> writer.println("502 Command $cmd not implemented")
                                }
                            }
                        }
                    }
                }
            }
        }
        "ftp://${getLocalIpAddress()}:$port"
    }

    fun stopFtpServer() {
        runCatching { ftpServerSocket?.close() }
        ftpServerSocket = null
        ftpServerJob?.cancel()
        ftpServerJob = null
    }

    suspend fun listRemoteDirectory(conn: RemoteConnection, remotePath: String): Result<List<FileItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (conn.protocol) {
                    RemoteProtocol.FTP, RemoteProtocol.FTPS -> listFtp(conn, remotePath)
                    RemoteProtocol.SFTP -> listSftp(conn, remotePath)
                    RemoteProtocol.SMB -> listSmb(conn, remotePath)
                    RemoteProtocol.WEBDAV -> listWebDav(conn, remotePath)
                }
            }
        }

    private fun listFtp(conn: RemoteConnection, path: String): List<FileItem> {
        val client = if (conn.protocol == RemoteProtocol.FTPS) FTPSClient() else FTPClient()
        try {
            client.connect(conn.host, conn.port)
            client.login(conn.username.ifBlank { "anonymous" }, conn.password)
            client.enterLocalPassiveMode()
            val files = client.listFiles(path)
            return files.filter { it.name != "." && it.name != ".." }.map { f ->
                val full = "${path.trimEnd('/')}/${f.name}"
                FileItem(
                    path = full,
                    name = f.name,
                    isDirectory = f.isDirectory,
                    size = f.size,
                    lastModified = f.timestamp?.timeInMillis ?: System.currentTimeMillis(),
                    isRemote = true
                )
            }
        } finally {
            runCatching { client.logout(); client.disconnect() }
        }
    }

    private fun listSftp(conn: RemoteConnection, path: String): List<FileItem> {
        val jsch = JSch()
        val session = jsch.getSession(conn.username, conn.host, conn.port)
        session.setPassword(conn.password)
        session.setConfig(Properties().apply { put("StrictHostKeyChecking", "no") })
        session.connect(10_000)
        val channel = session.openChannel("sftp") as ChannelSftp
        channel.connect(10_000)
        try {
            @Suppress("UNCHECKED_CAST")
            val entries = channel.ls(path.ifBlank { "/" }) as java.util.Vector<ChannelSftp.LsEntry>
            return entries.filter { it.filename != "." && it.filename != ".." }.map { e ->
                val full = "${path.trimEnd('/')}/${e.filename}"
                FileItem(
                    path = full,
                    name = e.filename,
                    isDirectory = e.attrs.isDir,
                    size = e.attrs.size,
                    lastModified = e.attrs.mTime * 1000L,
                    isRemote = true
                )
            }
        } finally {
            runCatching { channel.disconnect(); session.disconnect() }
        }
    }

    private fun listSmb(conn: RemoteConnection, path: String): List<FileItem> {
        val client = SMBClient()
        client.connect(conn.host, conn.port).use { connection ->
            val auth = AuthenticationContext(conn.username, conn.password.toCharArray(), "")
            val session = connection.authenticate(auth)
            val shareName = conn.shareOrPath.trim('/').substringBefore('/').ifBlank { "Shared" }
            val subPath = path.trim('/').removePrefix(shareName).trim('/')
            (session.connectShare(shareName) as DiskShare).use { share ->
                return share.list(subPath).filter { it.fileName != "." && it.fileName != ".." }.map { info ->
                    val isDir = (info.fileAttributes and 0x10L) != 0L
                    FileItem(
                        path = "/$shareName/${if (subPath.isEmpty()) info.fileName else "$subPath/${info.fileName}"}",
                        name = info.fileName,
                        isDirectory = isDir,
                        size = info.endOfFile,
                        lastModified = info.lastWriteTime.toEpochMillis(),
                        isRemote = true
                    )
                }
            }
        }
    }

    private fun listWebDav(conn: RemoteConnection, path: String): List<FileItem> {
        val scheme = if (conn.port == 443) "https" else "http"
        val url = "$scheme://${conn.host}:${conn.port}/${path.trimStart('/')}"
        val reqBuilder = Request.Builder()
            .url(url)
            .method("PROPFIND", "".toRequestBody(null))
            .header("Depth", "1")
        if (conn.username.isNotBlank()) {
            reqBuilder.header("Authorization", Credentials.basic(conn.username, conn.password))
        }
        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val hrefRegex = Regex("<[^:>]*:?href>([^<]+)</[^:>]*:?href>", RegexOption.IGNORE_CASE)
            return hrefRegex.findAll(body).drop(1).map { m ->
                val href = m.groupValues[1].trim()
                val isDir = href.endsWith("/")
                val name = href.trimEnd('/').substringAfterLast('/')
                FileItem(
                    path = href,
                    name = name.ifBlank { href },
                    isDirectory = isDir,
                    size = 0L,
                    lastModified = System.currentTimeMillis(),
                    isRemote = true
                )
            }.toList()
        }
    }
}
