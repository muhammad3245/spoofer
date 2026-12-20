package com.spooferpro.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.spooferpro.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val versionTag: String,
        val releaseNotes: String,
        val apkDownloadUrl: String?,
        val releasePageUrl: String,
        val assetSizeBytes: Long,
    ) : UpdateCheckResult

    data class UpToDate(val currentVersion: String) : UpdateCheckResult

    data class Failed(val reason: String) : UpdateCheckResult
}

@Singleton
class AppUpdateManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val okHttpClient: OkHttpClient,
        private val gson: Gson,
    ) {
        suspend fun checkForUpdate(): UpdateCheckResult =
            withContext(Dispatchers.IO) {
                try {
                    val releaseObj =
                        fetchReleaseObject(LATEST_RELEASE_URL)
                            ?: fetchFirstReleaseFromList(RELEASES_LIST_URL)
                            ?: return@withContext UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)

                    val tag = releaseObj.get("tag_name").asStringOrNull()?.trim().orEmpty()
                    if (tag.isBlank() || !isRemoteVersionNewer(BuildConfig.VERSION_NAME, tag)) {
                        return@withContext UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
                    }

                    val body = releaseObj.get("body").asStringOrNull()?.trim().orEmpty()
                    val htmlUrl = releaseObj.get("html_url").asStringOrNull()?.trim() ?: RELEASES_PAGE_URL
                    val assets = releaseObj.getAsJsonArray("assets")
                    var apkUrl: String? = null
                    var apkSize = 0L
                    assets?.forEach { elem ->
                        if (!elem.isJsonObject) return@forEach
                        val asset = elem.asJsonObject
                        val name = asset.get("name").asStringOrNull().orEmpty()
                        if (name.endsWith(".apk", ignoreCase = true) && apkUrl == null) {
                            apkUrl = asset.get("browser_download_url").asStringOrNull()
                            apkSize = asset.get("size").asLongOrNull() ?: 0L
                        }
                    }

                    UpdateCheckResult.UpdateAvailable(
                        versionTag = tag,
                        releaseNotes = body,
                        apkDownloadUrl = apkUrl,
                        releasePageUrl = htmlUrl,
                        assetSizeBytes = apkSize,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Exception) {
                    UpdateCheckResult.Failed(err.message ?: "Update check failed")
                }
            }

        suspend fun downloadApk(
            apkUrl: String,
            versionTag: String,
            onProgress: (Float) -> Unit,
        ): File? =
            withContext(Dispatchers.IO) {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { old -> old.delete() }
                val safeTag = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val targetFile = File(updatesDir, "SpooferPro-$safeTag.apk")
                val tempFile = File(updatesDir, "SpooferPro-$safeTag.apk.tmp")

                try {
                    val request =
                        Request.Builder()
                            .url(apkUrl)
                            .header("User-Agent", "SpooferPro/${BuildConfig.VERSION_NAME}")
                            .build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@withContext null
                        val body = response.body ?: return@withContext null
                        val totalBytes = body.contentLength()
                        var downloaded = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                val buffer = ByteArray(8 * 1024)
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    if (totalBytes > 0L) {
                                        onProgress((downloaded.toFloat() / totalBytes).coerceIn(0f, 1f))
                                    }
                                }
                            }
                        }
                        if (tempFile.renameTo(targetFile)) {
                            onProgress(1f)
                            targetFile
                        } else {
                            tempFile.delete()
                            null
                        }
                    }
                } catch (ce: CancellationException) {
                    tempFile.delete()
                    throw ce
                } catch (_: Exception) {
                    tempFile.delete()
                    null
                }
            }

        fun canRequestInstalls(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        }

        fun buildInstallPermissionIntent(): Intent {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }

        fun launchApkInstaller(apkFile: File): Boolean {
            if (!apkFile.exists()) return false
            return runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
                val intent =
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        private fun fetchReleaseObject(url: String): JsonObject? {
            val req =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SpooferPro/${BuildConfig.VERSION_NAME}")
                    .build()
            return okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                try {
                    gson.fromJson(body, JsonObject::class.java)
                } catch (_: Exception) {
                    null
                }
            }
        }

        private fun fetchFirstReleaseFromList(url: String): JsonObject? {
            val req =
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SpooferPro/${BuildConfig.VERSION_NAME}")
                    .build()
            return okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val arr =
                    try {
                        gson.fromJson(body, JsonArray::class.java)
                    } catch (_: Exception) {
                        null
                    } ?: return@use null
                arr.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            }
        }

        private fun JsonElement?.asStringOrNull(): String? = if (this != null && !isJsonNull && isJsonPrimitive) asString else null

        private fun JsonElement?.asLongOrNull(): Long? =
            if (this != null && !isJsonNull && isJsonPrimitive && asJsonPrimitive.isNumber) asLong else null

        companion object {
            const val RELEASES_PAGE_URL = "https://github.com/muhammad3245/spoofer/releases"
            private const val LATEST_RELEASE_URL = "https://api.github.com/repos/muhammad3245/spoofer/releases/latest"
            private const val RELEASES_LIST_URL = "https://api.github.com/repos/muhammad3245/spoofer/releases?per_page=1"

            fun isRemoteVersionNewer(
                currentVersion: String,
                remoteTag: String,
            ): Boolean {
                val curParts = parseVersionParts(currentVersion)
                val remParts = parseVersionParts(remoteTag)
                if (remParts.isEmpty() || curParts.isEmpty()) return false
                val maxLen = maxOf(curParts.size, remParts.size)
                for (i in 0 until maxLen) {
                    val c = curParts.getOrElse(i) { 0 }
                    val r = remParts.getOrElse(i) { 0 }
                    if (r != c) return r > c
                }
                return false
            }

            private fun parseVersionParts(version: String): List<Int> {
                val cleaned =
                    version.trim()
                        .removePrefix("v")
                        .removePrefix("V")
                        .substringBefore("-")
                if (cleaned.isBlank()) return emptyList()
                return cleaned.split(".").mapNotNull { it.toIntOrNull() }
            }
        }
    }
