package com.cleansweep.whatsapp

import android.app.Application
import com.cleansweep.whatsapp.quarantine.Quarantine
import java.io.File
import kotlin.concurrent.thread

/**
 * Runs the quarantine sweep at start-up, so space becomes real without the user
 * visiting the Quarantine screen.
 *
 * Not WorkManager on purpose: work-runtime's manifest adds
 * RECEIVE_BOOT_COMPLETED to the app, and ChatSweep declares exactly one
 * permission. The cost is that expiry is noticed on the next launch, not at the
 * exact hour; the UI says so.
 */
class ChatSweepApp : Application() {

    override fun onCreate() {
        super.onCreate()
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
}
