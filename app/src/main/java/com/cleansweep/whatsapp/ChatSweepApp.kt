package com.cleansweep.whatsapp

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import com.cleansweep.whatsapp.diagnostics.AppInfo
import com.cleansweep.whatsapp.diagnostics.CrashNote
import com.cleansweep.whatsapp.diagnostics.CrashTrace
import com.cleansweep.whatsapp.diagnostics.Redactor
import com.cleansweep.whatsapp.quarantine.Quarantine
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Runs the quarantine sweep at start-up, so space becomes real without the user
 * visiting the Quarantine screen.
 *
 * Not WorkManager on purpose: work-runtime's manifest adds
 * RECEIVE_BOOT_COMPLETED to the app, and ChatSweep declares exactly one
 * permission. The cost is that expiry is noticed on the next launch, not at the
 * exact hour; the UI says so.
 *
 * Also records the last uncaught crash as class names and frames only, in
 * filesDir/no_backup. The app never sends it; the user chooses.
 */
class ChatSweepApp : Application() {

    private val lastSweep = AtomicLong(0L)

    override fun onCreate() {
        super.onCreate()
        installCrashNote()
        sweepQuarantine()

        // "Deleted the next time you open or return to ChatSweep" must hold for
        // every entry point, not just the X-ray: recents can resume the deck or
        // Settings with no cold start. A short throttle keeps this cheap.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) = sweepQuarantine()
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    private fun sweepQuarantine() {
        // getExternalFilesDir is null when external storage is unavailable; there
        // is nothing to sweep then, and pretending otherwise would hide the fact.
        val quarantineDir = getExternalFilesDir(null) ?: return
        val now = System.currentTimeMillis()
        val previous = lastSweep.get()
        if (now - previous < SWEEP_THROTTLE_MS) return
        if (!lastSweep.compareAndSet(previous, now)) return

        thread(name = "quarantine-sweep") {
            runCatching {
                val q = Quarantine(File(quarantineDir, "quarantine"))
                q.entries()
                    .filter { it.movedAt <= now - Quarantine.RETENTION_MS }
                    .forEach { OpenActions.revokeFile(this, q.storedFile(it.id)) }
                if (q.purgeExpired(now) > 0) ScanState.markDirty(this)
            }
        }
    }

    private fun installCrashNote() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val once = AtomicBoolean(false)
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (once.compareAndSet(false, true)) {
                runCatching {
                    val (name, code) = AppInfo.version(this)
                    val facts = "ChatSweep $name ($code) · Android " +
                        "${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}) · " +
                        "${Build.MANUFACTURER} ${Build.MODEL}"
                    val trace = Redactor.redact(CrashTrace.classOnly(error.stackTraceToString()))
                    CrashNote.write(
                        File(filesDir, "no_backup"),
                        System.currentTimeMillis(),
                        facts,
                        trace
                    )
                }
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                error.printStackTrace()
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private companion object {
        const val SWEEP_THROTTLE_MS = 30_000L
    }
}
