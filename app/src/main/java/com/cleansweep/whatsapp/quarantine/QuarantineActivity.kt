package com.cleansweep.whatsapp.quarantine

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The safety net, visible. Lists what is parked, lets each file go back, and
 * gives the user the two levers that free space: purge now, or the automatic
 * purge three days after trashing.
 *
 * Nothing here can remove a file from WhatsApp; it can only remove files that
 * were already moved into quarantine.
 */
class QuarantineActivity : Activity() {

    private lateinit var quarantine: Quarantine
    private lateinit var decisions: DecisionStore
    private lateinit var duplicates: DuplicateIndex
    private lateinit var summary: TextView
    private lateinit var list: LinearLayout
    private lateinit var selfTestResult: TextView
    private var purgedOnOpen = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        val externalRoot = getExternalFilesDir(null)
        if (externalRoot == null) {
            finish()
            return
        }
        quarantine = Quarantine(File(externalRoot, "quarantine")).ensure()
        decisions = DecisionStore.shared(File(filesDir, "decisions.tsv"))
        duplicates = DuplicateIndex.shared(File(filesDir, "kept-hashes.tsv"))
        purgedOnOpen = quarantine.purgeExpired(System.currentTimeMillis())

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        root.addView(TextView(this).apply {
            text = "Quarantine"
            textSize = 30f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        summary = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(8), 0, 0)
        }
        root.addView(summary)

        root.addView(TextView(this).apply {
            text = "Gone from WhatsApp, still on the phone. Reclaimable, not freed, " +
                "until purged."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(6), 0, dp(18))
        })

        root.addView(ViewStyle.button(this, "Free space now (delete for good)", ViewStyle.Kind.DANGER) {
            confirmPurge()
        }, block())

        root.addView(ViewStyle.button(this, "Restore everything", ViewStyle.Kind.NEUTRAL) {
            var n = 0
            for (entry in quarantine.entries()) {
                if (quarantine.restore(entry)) {
                    decisions.forgetByPath(entry.originalPath)
                    duplicates.removePath(entry.originalPath)
                    n++
                }
            }
            render()
            summary.text = "$n files restored"
            renderSummary()
        }, block())

        selfTestResult = TextView(this).apply {
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(12), 0, 0)
        }

        if (isDebuggable() && !intent.getBooleanExtra(EXTRA_DEMO, false)) {
            root.addView(ViewStyle.button(this, "Self-test (own files only)", ViewStyle.Kind.NEUTRAL) {
                selfTest()
            }, block())
            root.addView(selfTestResult)
        }

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(20), 0, 0)
        }
        root.addView(list)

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
                text = "Empty. Nothing is waiting to be restored or purged."
                textSize = 13f
                setTextColor(Color.parseColor(ViewStyle.MUTED))
            })
            return
        }

        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }

            row.addView(TextView(this).apply {
                text = "${entry.originalPath.substringAfterLast('/')}\n" +
                    "${mb(entry.sizeBytes)} · ${stamp(entry.movedAt)}"
                textSize = 12f
                setTextColor(Color.parseColor(ViewStyle.TEXT))
                setPadding(0, 0, dp(12), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            row.addView(ViewStyle.button(this, "Restore", ViewStyle.Kind.NEUTRAL) {
                val ok = quarantine.restore(entry)
                if (ok) {
                    decisions.forgetByPath(entry.originalPath)
                    duplicates.removePath(entry.originalPath)
                }
                render()
                if (!ok) summary.text = "Could not restore; file may be missing"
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
            .setMessage("${mb(bytes)} leaves the phone. This is the only irreversible action you start.")
            .setPositiveButton("Delete") { _, _ ->
                val purged = quarantine.purgeAll()
                render()
                summary.text = "$purged files purged"
                renderSummary()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderSummary() {
        val entries = quarantine.entries()
        val bytes = entries.sumOf { it.sizeBytes }
        val orphans = quarantine.orphans().size
        val noun = if (entries.size == 1) "file" else "files"
        summary.text = buildString {
            append("${entries.size} $noun · ${mb(bytes)} reclaimable · ")
            append("purged $RETENTION_DAYS days after trashing")
            if (purgedOnOpen > 0) append(" · $purgedOnOpen expired purged on open")
            if (orphans > 0) append(" · $orphans unclaimed")
        }
    }

    /** Proves the move/restore round trip on our own files, never user data. */
    private fun selfTest() {
        selfTestResult.text = "running…"
        thread {
            val dir = File(cacheDir, "selftest").apply { mkdirs() }
            val test = Quarantine(File(cacheDir, "selftest-quarantine")).ensure()
            test.purgeAll()
            val stamp = System.currentTimeMillis()
            val sources = (1..5).map { i ->
                File(dir, "selftest-$stamp-$i.bin").apply {
                    writeBytes(ByteArray(i * 1024) { (it % 251).toByte() })
                }
            }
            val sizes = sources.associateWith { it.length() }
            val now = System.currentTimeMillis()

            val pairs = sources.map { it to test.moveIn(it, now) }

            val movedFive = pairs.all { (src, entry) ->
                entry != null &&
                    !src.exists() &&
                    test.storedFile(entry.id).length() == sizes.getValue(src)
            }
            val restoredFive = pairs.all { (src, entry) ->
                entry != null &&
                    test.restore(entry) &&
                    src.isFile &&
                    src.length() == sizes.getValue(src)
            }

            val purgedSource = File(dir, "selftest-purge-$stamp.bin").apply { writeBytes(ByteArray(2048)) }
            val purgedEntry = test.moveIn(purgedSource, now)
            val purgedOne = purgedEntry != null &&
                test.purgeAll() == 1 &&
                !test.storedFile(purgedEntry.id).exists()

            val journalEmpty = test.entries().isEmpty()
            sources.forEach { it.delete() }
            purgedSource.delete()
            test.purgeAll()

            val pass = movedFive && restoredFive && purgedOne && journalEmpty
            val line = "self-test ${if (pass) "PASS" else "FAIL"}\n" +
                "movedFive=$movedFive restoredFive=$restoredFive " +
                "purgedOne=$purgedOne journalEmpty=$journalEmpty"

            runOnUiThread {
                selfTestResult.text = line
                render()
            }
        }
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun block() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(10) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun mb(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    private fun stamp(epochMs: Long): String =
        SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(epochMs))

    private companion object {
        /** Single source of truth lives in [Quarantine.RETENTION_MS]. */
        val RETENTION_DAYS: Long = Quarantine.RETENTION_MS / (24L * 60 * 60 * 1000)
        const val EXTRA_DEMO = "demo"
    }
}
