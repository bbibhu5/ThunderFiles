package com.bindasb.thunderfiles.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.bindasb.thunderfiles.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AppManagerEngine(private val context: Context) {

    suspend fun getInstalledApps(includeSystem: Boolean): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(PackageManager.GET_META_DATA)
        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSystem) return@mapNotNull null
            val apkFile = File(appInfo.sourceDir)
            InstalledAppInfo(
                packageName = pkg.packageName,
                appName = pm.getApplicationLabel(appInfo).toString(),
                versionName = pkg.versionName ?: "1.0",
                apkPath = appInfo.sourceDir,
                apkSize = if (apkFile.exists()) apkFile.length() else 0L,
                isSystemApp = isSystem
            )
        }.sortedBy { it.appName.lowercase() }
    }

    suspend fun backupApk(app: InstalledAppInfo): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val backupDir = File(Environment.getExternalStorageDirectory(), "ThunderFiles/APK_Backups")
            if (!backupDir.exists()) backupDir.mkdirs()
            val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dst = File(backupDir, "${safeName}_v${app.versionName}.apk")
            File(app.apkPath).copyTo(dst, overwrite = true)
            dst
        }
    }

    fun installApk(apkPath: String) {
        val file = File(apkPath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
