package me.watchy.tv

import android.app.Activity
import android.app.Dialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.TextView
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.lang.ref.WeakReference
import java.util.concurrent.TimeUnit

/**
 * Checks GitHub Releases for a newer APK and installs it.
 *
 * One "Update" goes all the way to the system install prompt: the download runs in this
 * object's own scope (not the screen's), the APK goes into a [PackageInstaller] session, and
 * the session reports back to [UpdateReceiver]. Every failure, including an installer that
 * never shows up, ends in a "Couldn't update" dialog with Try again. When the install
 * permission is missing, the update waits in [pending] and starts by itself once the user
 * comes back from Settings with it turned on.
 */
object Updater {
    // Android TV keeps the app in memory when you leave it, so "once per launch" isn't
    // enough: check whenever the home screen comes to the foreground, at most every
    // 15 minutes, and after "Later" don't ask again for 6 hours.
    private var busy = false
    private var lastCheck = 0L
    private var snoozedUntil = 0L
    private const val CHECK_EVERY = 15 * 60_000L
    private const val SNOOZE = 6 * 60 * 60_000L
    /** How long the installer may take to ask for confirmation before we call it a failure. */
    private const val INSTALLER_TIMEOUT = 60_000L
    private const val TAG = "WatchyUpdater"

    data class Release(val tag: String, val url: String)

    /** What [check] does when the home screen comes to the foreground. */
    enum class Step { SHOW_CONFIRM, SHOW_FAILURE, WAIT, INSTALL_PENDING, ASK_PERMISSION_AGAIN, CHECK }

    fun nextStep(hasFailure: Boolean, installing: Boolean, hasPending: Boolean, canInstall: Boolean, hasConfirm: Boolean = false): Step = when {
        hasConfirm -> Step.SHOW_CONFIRM
        installing -> Step.WAIT
        hasFailure -> Step.SHOW_FAILURE
        hasPending && canInstall -> Step.INSTALL_PENDING
        hasPending -> Step.ASK_PERMISSION_AGAIN
        else -> Step.CHECK
    }

    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var host: WeakReference<Activity>? = null
    /** The update the user chose; kept for Try again and while waiting on the permission. */
    private var release: Release? = null
    private var pending = false
    /** From Update until the installer asks for confirmation (or the attempt fails). */
    private var installing = false
    /** A failure that happened while no screen was up; shown at the next [check]. */
    private var failure: String? = null
    private var progress: Dialog? = null
    private var watchdog: Job? = null
    /** Counts attempts, so a late watchdog or status from an older attempt is ignored. */
    private var attempt = 0
    /** The installer's confirm screen, held when it arrived while no screen of ours was up. */
    private var confirm: Intent? = null

    // The chosen update and "waiting on the permission" survive the process being killed
    // while the user is in Settings (low-memory TVs do that).
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("watchy_update", Context.MODE_PRIVATE)

    private fun remember(c: Context, r: Release?, waiting: Boolean) {
        release = r; pending = waiting
        prefs(c).edit().apply {
            if (r == null || !waiting) clear()
            else putString("tag", r.tag).putString("url", r.url).putBoolean("pending", true)
        }.apply()
    }

    private fun restore(c: Context) {
        if (release != null) return
        val p = prefs(c)
        val tag = p.getString("tag", null); val url = p.getString("url", null)
        if (tag != null && url != null && p.getBoolean("pending", false)) {
            if (newer(tag, BuildConfig.VERSION_NAME)) { release = Release(tag, url); pending = true }
            else p.edit().clear().apply()
        }
    }

    fun newer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.trimStart('v', 'V').split('.', '-').map { it.toIntOrNull() ?: 0 }
        val a = parts(latest); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun check(activity: Activity) {
        host = WeakReference(activity)
        restore(activity)
        val r = release
        when (nextStep(failure != null, installing, pending && r != null, canInstall(activity), confirm != null)) {
            Step.SHOW_CONFIRM -> {
                val c = confirm!!; confirm = null
                if (runCatching { activity.startActivity(c) }.isSuccess) finishAttempt()
                else fail("The TV's installer didn't open.")
                return
            }
            Step.WAIT -> return
            Step.SHOW_FAILURE -> { val f = failure!!; failure = null; showFailure(activity, f); return }
            Step.INSTALL_PENDING -> { remember(activity, r, waiting = false); install(activity, r!!); return }
            // Ask once more; "Open settings" waits again, anything else drops it, so no dialog loop.
            Step.ASK_PERMISSION_AGAIN -> { remember(activity, r, waiting = false); askPermission(activity, again = true); return }
            Step.CHECK -> {}
        }
        val now = System.currentTimeMillis()
        if (busy || BuildConfig.UPDATE_REPO.isEmpty() || now < snoozedUntil || now - lastCheck < CHECK_EVERY) return
        busy = true
        lastCheck = now
        scope.launch {
            try {
                val found = runCatching { latest(activity) }.getOrNull() ?: return@launch
                if (!newer(found.tag, BuildConfig.VERSION_NAME) || activity.isFinishing || activity.isDestroyed) return@launch
                showTvDialog(activity, "Update available",
                    "Watchy ${found.tag.trimStart('v')} is available (you have ${BuildConfig.VERSION_NAME}).", listOf(
                        DialogButton("Update", primary = true, icon = R.drawable.ic_ph_download_simple) { install(activity, found) },
                        DialogButton("Later", primary = false) { snooze() },
                    ), onCancel = { snooze() })
            } finally {
                busy = false
            }
        }
    }

    private fun snooze() { snoozedUntil = System.currentTimeMillis() + SNOOZE }

    private fun canInstall(a: Context) = Build.VERSION.SDK_INT < 26 || a.packageManager.canRequestPackageInstalls()

    private suspend fun latest(a: Activity): Release? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json").build()
        a.api.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@withContext null
            val j = JSONObject(r.body!!.string())
            val assets = j.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) return@withContext Release(j.getString("tag_name"), asset.getString("browser_download_url"))
            }
            null
        }
    }

    private fun askPermission(a: Activity, again: Boolean) {
        showTvDialog(a, "Allow updates",
            if (again) "Watchy still can't install apps. Turn on \"Install unknown apps\" for Watchy on the next screen, then come back. The update starts by itself."
            else "To update itself, Watchy needs permission to install apps. Turn it on for Watchy on the next screen, then come back. The update starts by itself.",
            listOf(
                DialogButton("Open settings", primary = true) {
                    remember(a, release, waiting = true)
                    val open = runCatching {
                        a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
                    }
                    if (open.isFailure) {
                        remember(a, release, waiting = false)
                        showFailure(a, "This TV has no screen for that setting. Turn on \"Install unknown apps\" for Watchy in the TV's Settings, under Apps or Security.")
                    }
                },
                DialogButton("Cancel", primary = false) { remember(a, release, waiting = false); snooze() },
            ), onCancel = { remember(a, release, waiting = false); snooze() })
    }

    private fun install(a: Activity, r: Release) {
        if (installing) return // a stale Update / Try again button
        release = r
        if (!canInstall(a)) { askPermission(a, again = false); return }
        installing = true
        confirm = null
        watchdog?.cancel(); watchdog = null
        val id = ++attempt
        val dialog = showTvDialog(a, "Downloading update…", "Starting…", emptyList(), cancelable = false)
        progress = dialog
        val body = dialog.window?.decorView?.findViewWithTag<TextView>(DIALOG_BODY)
        val app = a.applicationContext
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    download(app, r.url) { pct -> scope.launch { body?.text = "$pct%" } }
                }
                body?.text = "Opening the installer…"
                withContext(Dispatchers.IO) { commit(app, file) }
                // The installer answers through UpdateReceiver (possibly already). If it never does, say so.
                if (installing && attempt == id) watchdog = scope.launch {
                    delay(INSTALLER_TIMEOUT)
                    if (installing && attempt == id && confirm == null) fail("The TV's installer didn't open.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "update failed", e)
                fail(downloadErrorText(e))
            }
        }
    }

    private fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File {
        val f = File(ctx.cacheDir, "updates/watchy.apk").apply { parentFile?.mkdirs(); delete() }
        val http = ctx.api.http.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw HttpError(r.code)
            val body = r.body ?: throw IOException("empty body")
            f.outputStream().use { out -> copyWithProgress(body.byteStream(), out, body.contentLength(), onProgress) }
        }
        if (f.length() == 0L) throw IOException("empty download")
        return f
    }

    private fun commit(ctx: Context, file: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(file.length())
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { s ->
                s.openWrite("watchy.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    s.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val status = PendingIntent.getBroadcast(ctx, id, Intent(ctx, UpdateReceiver::class.java), flags)
                s.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    /** Called by [UpdateReceiver] on the main thread with the session's status. */
    internal fun onStatus(ctx: Context, status: Int, message: String?, confirm: Intent?) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (confirm == null) { fail("The TV's installer didn't open."); return }
                val h = startedHost()
                if (h == null) {
                    // Android 10+ silently blocks activity starts from the background, so hold the
                    // prompt and open it when the user is back in Watchy (check()).
                    this.confirm = confirm
                    watchdog?.cancel(); watchdog = null
                    return
                }
                val ok = runCatching { h.startActivity(confirm) }
                if (ok.isFailure) { Log.w(TAG, "installer prompt", ok.exceptionOrNull()); fail("The TV's installer didn't open."); return }
                // The prompt is up: from here the system owns it. A failure still reports back.
                finishAttempt()
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> finishAttempt()
            else -> {
                Log.w(TAG, "install failed: status $status ${message ?: ""}")
                fail(failureText(status))
            }
        }
    }

    private fun finishAttempt() {
        installing = false
        watchdog?.cancel(); watchdog = null
        progress?.let { runCatching { it.dismiss() } }; progress = null
    }

    private fun fail(text: String) {
        finishAttempt()
        val h = startedHost()
        if (h != null) showFailure(h, text) else failure = text
    }

    private fun showFailure(a: Activity, text: String) {
        val r = release
        showTvDialog(a, "Couldn't update Watchy", text, listOfNotNull(
            r?.let { DialogButton("Try again", primary = true) { install(a, it) } },
            DialogButton(if (r == null) "OK" else "Later", primary = r == null) { snooze() },
        ), onCancel = { snooze() })
    }

    private fun startedHost(): Activity? = host?.get()?.takeIf {
        !it.isFinishing && !it.isDestroyed &&
            (it as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
    }

    class HttpError(val code: Int) : IOException("HTTP $code")

    fun downloadErrorText(e: Throwable): String = when (e) {
        is HttpError -> "GitHub answered HTTP ${e.code} for the download. Try again in a minute."
        is IOException -> "The download didn't finish. Check the TV's internet connection and try again."
        else -> "Something went wrong while preparing the update."
    }

    fun failureText(status: Int): String = when (status) {
        PackageInstaller.STATUS_FAILURE_STORAGE -> "There isn't enough free space on the TV. Remove an app or two and try again."
        PackageInstaller.STATUS_FAILURE_INVALID -> "The downloaded update was damaged. Try again."
        PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
            "The update doesn't match the Watchy installed on this TV. Uninstall Watchy and install the latest version from GitHub."
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "The TV blocked the install. Check that \"Install unknown apps\" is on for Watchy."
        else -> "The install didn't finish. Try again."
    }

    /** Copies [input] to [output], calling [onProgress] with 0–100 each time the percentage changes. */
    fun copyWithProgress(input: InputStream, output: OutputStream, total: Long, onProgress: (Int) -> Unit): Long {
        val buf = ByteArray(64 * 1024)
        var done = 0L
        var last = -1
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            output.write(buf, 0, n)
            done += n
            if (total > 0) {
                val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                if (pct != last) { last = pct; onProgress(pct) }
            }
        }
        return done
    }
}

/** Receives the [PackageInstaller] session status for [Updater]. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Updater.onStatus(
            ctx.applicationContext,
            intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
            intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java),
        )
    }
}
