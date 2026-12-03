package com.cleansweep.whatsapp.quarantine

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Gate 4: the safety net, visible. Lists what is parked, lets each file go back,
 * and gives the user the two levers that actually free space: "free space now"
 * and the automatic purge after 24 hours.
 *
 * Nothing here can remove a file from WhatsApp; it can only remove files that
 * were already moved into quarantine.
 */
class QuarantineActivity : Activity() {

    private lateinit var quarantine: Quarantine
    private lateinit var summary: TextView
    private lateinit var list: LinearLayout
    private lateinit var selfTestResult: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        quarantine = Quarantine(File(getExternalFilesDir(null), "quarantine")).ensure()

        // Anything older than the undo window goes before the user sees the list.
        quarantine.purgeOlderThan(System.currentTimeMillis() - UNDO_WINDOW_MS)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 72, 40, 48)
        }

        root.addView(TextView(this).apply {
            text = "Quarantine"
            textSize = 28f
        })

        summary = TextView(this).apply {
            textSize = 13f
            setPadding(0, 16, 0, 0)
        }
        root.addView(summary)

        root.addView(TextView(this).apply {
            text = "Files here are gone from WhatsApp but still on the phone. " +
                "They count as reclaimable, not freed, until they are purged."
            textSize = 12f
            setPadding(0, 12, 0, 20)
        })

        root.addView(Button(this).apply {
            text = "Free space now (purge everything)"
            setBackgroundColor(android.graphics.Color.parseColor("#B3261E"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener { confirmPurge() }
        })

        root.addView(Button(this).apply {
            text = "Restore everything"
            setOnClickListener {
                val n = quarantine.restoreAll()
                render()
                summary.text = "$n files restored"
                renderSummary()
            }
        })

        selfTestResult = TextView(this).apply {
            textSize = 11f
            setPadding(0, 16, 0, 0)
            typeface = android.graphics.Typeface.MONOSPACE
        }

        if (isDebuggable()) {
            root.addView(Button(this).apply {
                text = "Self-test (five own files, no WhatsApp data)"
                setOnClickListener { selfTest() }
            })
            root.addView(selfTestResult)
        }

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 24, 0, 0)
        }
        root.addView(list)

        if (intent?.getBooleanExtra("selftest", false) == true) selfTest()

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        renderSummary()
        list.removeAllViews()

        val entries = quarantine.entries()
        if (entries.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Empty."
                textSize = 14f
            })
            return
        }

        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 12)
            }
            row.addView(TextView(this).apply {
                text = "${entry.originalPath.substringAfterLast('/')}\n" +
                    "${mb(entry.sizeBytes)} · ${stamp(entry.movedAt)}"
                textSize = 12f
                setPadding(0, 0, 16, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Button(this).apply {
                text = "Restore"
                setOnClickListener {
                    val ok = quarantine.restore(entry)
                    render()
                    if (!ok) summary.text = "Could not restore; file may be missing"
                }
            })
            list.addView(row)
        }
    }

    private fun confirmPurge() {
        val count = quarantine.entries().size + quarantine.orphans().size
        if (count == 0) {
            summary.text = "Nothing to purge"
            return
        }
        val bytes = quarantine.entries().sumOf { it.sizeBytes }

        android.app.AlertDialog.Builder(this)
            .setTitle("Delete $count files for good?")
            .setMessage(
                "${mb(bytes)} leaves the phone. This is the only irreversible " +
                    "button in the app."
            )
            .setPositiveButton("Delete") { _, _ ->
                val purged = quarantine.purgeAll()
                render()
                summary.text = "$purged files purged"
                renderSummary()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderSummary() {        val entries = quarantine.entries()
        val bytes = entries.sumOf { it.sizeBytes }
        val orphans = quarantine.orphans().size
        summary.text = buildString {
            append("${entries.size} files · ${mb(bytes)} reclaimable · auto-purge after 24 h")
            if (orphans > 0) append(" · $orphans unclaimed")
        }
    }

    /**
     * Gate 4 acceptance, run on the real filesystem with files we create
     * ourselves: move five, restore five, purge one, and check the journal ends
     * empty. Touches no WhatsApp data.
     *
     * The source lives under getExternalFilesDir, the same volume WhatsApp's
     * media is on, so the rename path is the one the product will actually use.
     */
    private fun selfTest() {
        selfTestResult.text = "running…"
        thread {
            val dir = File(getExternalFilesDir(null), "selftest").apply { mkdirs() }
            val stamp = System.currentTimeMillis()
            val sources = (1..5).map { i ->
                File(dir, "selftest-$stamp-$i.bin").apply {
                    writeBytes(ByteArray(i * 1024) { (it % 251).toByte() })
                }
            }
            val sizes = sources.associateWith { it.length() }
            val now = System.currentTimeMillis()

            val pairs = sources.map { it to quarantine.moveIn(it, now) }

            val movedFive = pairs.all { (src, entry) ->
                entry != null &&
                    !src.exists() &&
                    quarantine.storedFile(entry.id).length() == sizes.getValue(src)
            }
            val restoredFive = pairs.all { (src, entry) ->
                entry != null &&
                    quarantine.restore(entry) &&
                    src.isFile &&
                    src.length() == sizes.getValue(src) &&
                    src.readBytes().contentEquals(ByteArray(sizes.getValue(src).toInt()) { (it % 251).toByte() })
            }

            // One more file, purged rather than restored.
            val purgedSource = File(dir, "selftest-purge-$stamp.bin").apply { writeBytes(ByteArray(2048)) }
            val purgedEntry = quarantine.moveIn(purgedSource, now)
            val purgedOne = purgedEntry != null &&
                quarantine.purgeAll() == 1 &&
                !quarantine.storedFile(purgedEntry.id).exists()

            val journalEmpty = quarantine.entries().isEmpty()
            sources.forEach { it.delete() }
            purgedSource.delete()

            val pass = movedFive && restoredFive && purgedOne && journalEmpty
            val line = "self-test ${if (pass) "PASS" else "FAIL"}\n" +
                "movedFive=$movedFive restoredFive=$restoredFive " +
                "purgedOne=$purgedOne journalEmpty=$journalEmpty"

            android.util.Log.i("ChatSweepQuarantine", line)
            runOnUiThread {
                selfTestResult.text = line
                render()
            }
        }
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun mb(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    private fun stamp(epochMs: Long): String =
        SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(epochMs))

    private companion object {
        const val UNDO_WINDOW_MS = 24L * 60 * 60 * 1000
    }
}
