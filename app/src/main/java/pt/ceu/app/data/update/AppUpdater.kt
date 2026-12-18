package pt.ceu.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import pt.ceu.app.BuildConfig
import pt.ceu.app.domain.util.AppVersion
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Path

/** GitHub REST API, public data only (no token). Base URL: https://api.github.com/ */
interface GitHubApi {
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun latestRelease(@Path("owner") owner: String, @Path("repo") repo: String): GitHubRelease
}

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
)

data class AppUpdate(
    val version: String,
    val notes: String?,
    val apkUrl: String,
    val sizeBytes: Long,
    val pageUrl: String,
)

sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    /** The repository has no published release (or none with an APK) yet. */
    data object NoReleases : UpdateCheck
    data class Available(val update: AppUpdate) : UpdateCheck
}

/**
 * In-app updates from the repository's GitHub Releases: the latest release's tag ("v0.2.0") is
 * compared with the installed version, its .apk asset is downloaded to the cache and handed to
 * the system installer. Android itself only accepts the update if it is signed with the same key.
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: GitHubApi,
    private val client: OkHttpClient,
) {

    suspend fun check(): UpdateCheck = withContext(Dispatchers.IO) {
        val release = try {
            api.latestRelease(OWNER, REPO)
        } catch (e: HttpException) {
            if (e.code() == 404) return@withContext UpdateCheck.NoReleases else throw e
        }
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            ?: return@withContext UpdateCheck.NoReleases
        val version = release.tagName.removePrefix("v")
        if (!AppVersion.isNewer(version, BuildConfig.VERSION_NAME)) return@withContext UpdateCheck.UpToDate
        UpdateCheck.Available(
            AppUpdate(
                version = version,
                notes = release.body?.trim()?.takeIf { it.isNotEmpty() },
                apkUrl = apk.downloadUrl,
                sizeBytes = apk.size,
                pageUrl = release.htmlUrl,
            ),
        )
    }

    /** Downloads the APK, reporting progress from 0 to 1 (null while the size is unknown), and checks it. */
    suspend fun download(update: AppUpdate, onProgress: (Float?) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATES_DIR).apply {
            mkdirs()
            listFiles()?.forEach { it.delete() } // keep only the latest download
        }
        val file = File(dir, "ceu-${update.version}.apk")
        val request = Request.Builder().url(update.apkUrl).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            val total = body.contentLength().takeIf { it > 0 } ?: update.sizeBytes.takeIf { it > 0 }
            body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var reported = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (done - reported >= 256 * 1024) {
                            reported = done
                            onProgress(total?.let { (done.toFloat() / it).coerceAtMost(1f) })
                        }
                    }
                }
            }
        }
        onProgress(1f)
        verify(file)
        file
    }

    /** Refuses files that are not a newer build of this app (a corrupt download, or the wrong file). */
    private fun verify(file: File) {
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(file.path, 0)
        if (archive == null || archive.packageName != context.packageName) {
            file.delete()
            throw IOException("The downloaded file is not a Céu APK")
        }
        val installed = pm.getPackageInfo(context.packageName, 0)
        if (PackageInfoCompat.getLongVersionCode(archive) <= PackageInfoCompat.getLongVersionCode(installed)) {
            file.delete()
            throw IOException("The downloaded APK is not newer than the installed app")
        }
    }

    /** Android 8+: the user must allow this app to install apps (once). */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Opens the system installer, which asks the user to confirm. */
    fun install(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    companion object {
        const val OWNER = "pedrosilva817"
        const val REPO = "Ceu"
        const val RELEASES_URL = "https://github.com/$OWNER/$REPO/releases"
        private const val UPDATES_DIR = "updates"
    }
}
