package com.v2ray.ang.handler

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.util.JsonUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Owns the Lite-only, explicitly requested update download. Uses ordinary authenticated HTTPS,
 * independent of the MASQUE gateway trust choice. Android still verifies the APK on installation. */
internal object LiteUpdateManager {
    const val PACKAGE = "com.rouzka.aetherlite.review"
    private const val MAX_APK_BYTES = 160L * 1024 * 1024
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.MINUTES)
        .followSslRedirects(false)
        .build()

    class SigningMismatch : IllegalStateException("Update signing identity differs from installed APK")

    suspend fun check(): CheckUpdateResult = withContext(Dispatchers.IO) {
        check(BuildConfig.APPLICATION_ID == PACKAGE)
        val current = checkNotNull(LiteUpdatePolicy.version(BuildConfig.VERSION_NAME))
        val request = Request.Builder().url(LiteUpdatePolicy.RELEASES)
            .header("Accept", "application/vnd.github+json").build()
        val releases = client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Lite release lookup failed (HTTP ${response.code})" }
            val body = checkNotNull(response.body)
            val payload = body.string()
            check(payload.length <= 8 * 1024 * 1024)
            JsonUtil.fromJsonSafe(payload, Array<GitHubRelease>::class.java)
                ?: error("Invalid Lite release response")
        }
        val candidate = LiteUpdatePolicy.newest(releases.toList())
            ?: return@withContext CheckUpdateResult(hasUpdate = false, error = LiteUpdatePolicy.NO_RELEASE)
        if (candidate.version <= current) return@withContext CheckUpdateResult(hasUpdate = false)
        CheckUpdateResult(true, candidate.version.toString(), candidate.notes, candidate.url, isPreRelease = true)
    }

    suspend fun downloadVerified(context: Context, url: String): Uri = withContext(Dispatchers.IO) {
        check(context.packageName == PACKAGE)
        val candidate = checkNotNull(LiteUpdatePolicy.versionOfUrl(url))
        val current = checkNotNull(LiteUpdatePolicy.version(BuildConfig.VERSION_NAME))
        check(candidate > current)
        val dir = File(context.cacheDir, "lite-updates")
        check(dir.isDirectory || dir.mkdirs())
        dir.listFiles()?.filter { it.isFile && System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }
        val apk = File.createTempFile("aether-lite-", ".apk", dir)
        var verified = false
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "Lite APK download failed (HTTP ${response.code})" }
                val body = checkNotNull(response.body)
                check(body.contentLength() <= MAX_APK_BYTES)
                body.byteStream().use { input ->
                    apk.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var count = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            count += read
                            check(count <= MAX_APK_BYTES) { "Lite APK exceeds size limit" }
                            output.write(buffer, 0, read)
                        }
                        check(count > 0 && (body.contentLength() < 0 || count == body.contentLength()))
                    }
                }
            }
            coroutineContext.ensureActive()
            val pm = context.packageManager
            val installed = installedPackage(pm, context.packageName)
            val update = checkNotNull(archivePackage(pm, apk.absolutePath)) { "Invalid APK" }
            check(update.packageName == context.packageName)
            check(update.longVersionCode > installed.longVersionCode) { "Not a newer APK" }
            check(LiteUpdatePolicy.version(update.versionName.orEmpty()) == candidate)
            if (signers(update).isEmpty() || signers(update) != signers(installed)) throw SigningMismatch()
            FileProvider.getUriForFile(context, "${context.packageName}.cache", apk).also { verified = true }
        } finally {
            if (!verified) apk.delete()
        }
    }

    private fun signers(info: PackageInfo): Set<List<Byte>> =
        info.signingInfo?.apkContentsSigners.orEmpty().map {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toList()
        }.toSet()

    // API 29-32 lack the typed PackageInfoFlags overload; remove fallback when minSdk >= 33.
    @Suppress("DEPRECATION")
    private fun installedPackage(pm: PackageManager, packageName: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33)
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        else pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)

    @Suppress("DEPRECATION")
    private fun archivePackage(pm: PackageManager, path: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= 33)
            pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        else pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
}
