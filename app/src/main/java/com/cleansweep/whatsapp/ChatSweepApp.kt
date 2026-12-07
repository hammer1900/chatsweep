package com.cleansweep.whatsapp

import android.app.Application
import android.os.Build
import com.cleansweep.whatsapp.diagnostics.AppInfo
import com.cleansweep.whatsapp.diagnostics.CrashNote
import com.cleansweep.whatsapp.diagnostics.CrashTrace
import com.cleansweep.whatsapp.diagnostics.Redactor
import com.cleansweep.whatsapp.quarantine.Quarantine
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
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

    override fun onCreate() {
        super.onCreate()
        installCrashNote()

        // getExternalFilesDir is null when external storage is unavailable; there
        // is nothing to sweep then, and pretending otherwise would hide the fact.
        val quarantineDir = getExternalFilesDir(null) ?: return
        thread(name = "quarantine-sweep") {
            runCatching {
                Quarantine(File(quarantineDir, "quarantine"))
                    .purgeExpired(System.currentTimeMillis())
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
}
