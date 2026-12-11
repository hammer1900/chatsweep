package com.cleansweep.whatsapp.quarantine

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.cleansweep.whatsapp.Bytes
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.ui.Insets
import com.cleansweep.whatsapp.ui.Plurals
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
    private lateinit var notice: TextView
    private lateinit var list: LinearLayout
    private lateinit var purgeButton: Button
    private lateinit var purgeCaption: TextView
    private lateinit var restoreAllButton: Button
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
            setPadding(dp(24), dp(24), dp(24), dp(8))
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
            text = "Gone from WhatsApp, still on the phone. Deleted at the first app " +
                "start after 3 days."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(6), 0, dp(14))
        })

        notice = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            setPadding(0, 0, 0, dp(8))
            visibility = TextView.GONE
        }
        root.addView(notice)

        restoreAllButton = ViewStyle.button(this, "Restore everything", ViewStyle.Kind.NEUTRAL) {
            var n = 0
            for (entry in quarantine.entries()) {
                if (quarantine.restore(entry)) {
                    decisions.forgetByPath(entry.originalPath)
                    duplicates.removePath(entry.originalPath)
                    n++
                }
            }
            render()
            showNotice(
                if (n == 1) "Restored. It is back in New." else "$n files restored. They are back in New."
            )
        }
        root.addView(restoreAllButton, block())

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
            setPadding(0, dp(16), 0, dp(8))
        }
        root.addView(
            ScrollView(this).apply { addView(list) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        purgeButton = ViewStyle.button(this, "Nothing to delete", ViewStyle.Kind.DANGER) {
            confirmPurge()
        }.apply { isEnabled = false }
        purgeCaption = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(6), 0, 0)
        }
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        dock.addView(purgeButton, block())
        dock.addView(purgeCaption)
        root.addView(dock)

        Insets.edgeToEdge(this, root)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        renderSummary()
        list.removeAllViews()

        val now = System.currentTimeMillis()
        val entries = existingEntries()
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
                setPadding(0, dp(8), 0, dp(8))
            }

            val labels = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
                setPadding(0, 0, dp(12), 0)
            }
            labels.addView(TextView(this).apply {
                text = entry.originalPath.substringAfterLast('/')
                textSize = 15f
                setTextColor(Color.parseColor(ViewStyle.TEXT))
            })
            labels.addView(TextView(this).apply {
                text = "${daysLeftText(entry, now)} · ${Bytes.format(entry.sizeBytes)} · " +
                    "trashed ${stamp(entry.movedAt)}"
                textSize = 11f
                setTextColor(Color.parseColor(ViewStyle.MUTED))
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(labels)

            row.addView(ViewStyle.button(this, "Restore", ViewStyle.Kind.NEUTRAL) {
                val ok = quarantine.restore(entry)
                if (ok) {
                    decisions.forgetByPath(entry.originalPath)
                    duplicates.removePath(entry.originalPath)
                }
                render()
                showNotice(
                    if (ok) "Restored. It is back in New."
                    else "Could not restore; the file is missing"
                )
            })
            list.addView(row)
        }
    }

    /** Journal rows whose bytes are still there; a missing file frees nothing. */
    private fun existingEntries() =
        quarantine.entries().filter { quarantine.storedFile(it.id).isFile }

    private fun daysLeftText(entry: QuarantinedFile, now: Long): String {
        val days = Quarantine.daysLeft(entry, now)
        return when {
            days <= 0 -> "Deletes next time ChatSweep opens"
            days == 1L -> "1 day left"
            else -> "$days days left"
        }
    }

    private fun showNotice(text: String) {
        notice.text = text
        notice.visibility = TextView.VISIBLE
    }

    private fun confirmPurge() {
        val entries = existingEntries()
        val orphans = quarantine.orphans()
        val count = entries.size + orphans.size
        if (count == 0) {
            showNotice("Nothing to delete")
            return
        }
        val bytes = entries.sumOf { it.sizeBytes } + orphans.sumOf { it.length() }
        val message = if (count == 1) {
            "It leaves the phone now, even though it still has days left. " +
                "${Bytes.format(bytes)} is reclaimable. This is the only " +
                "irreversible action on your media."
        } else {
            "All ${Plurals.files(count)} leave the phone now, even though they " +
                "still have days left. ${Bytes.format(bytes)} is reclaimable. " +
                "This is the only irreversible action on your media."
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Delete ${Plurals.files(count)} for good?")
            .setMessage(message)
            .setPositiveButton("Delete") { _, _ ->
                val before = existingEntries().sumOf { it.sizeBytes } +
                    quarantine.orphans().sumOf { it.length() }
                quarantine.purgeAll()
                val after = existingEntries().sumOf { it.sizeBytes } +
                    quarantine.orphans().sumOf { it.length() }
                val freed = (before - after).coerceAtLeast(0)
                render()
                showNotice("Freed ${Bytes.format(freed)}.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderSummary() {
        val entries = existingEntries()
        val bytes = entries.sumOf { it.sizeBytes }
        val orphans = quarantine.orphans().size
        val deletable = entries.size + orphans

        summary.text = buildString {
            append("${Plurals.files(entries.size)} · ${Bytes.format(bytes)} reclaimable · ")
            append("purged $RETENTION_DAYS days after trashing")
            if (purgedOnOpen > 0) append(" · $purgedOnOpen expired purged on open")
            if (orphans > 0) append(" · $orphans unclaimed")
        }

        purgeButton.isEnabled = deletable > 0
        purgeButton.text = if (deletable == 0) {
            "Nothing to delete"
        } else {
            "Delete ${Plurals.files(deletable)} for good"
        }
        if (deletable == 0) {
            purgeButton.background = ViewStyle.outline("#3A4245")
            purgeButton.setTextColor(Color.parseColor(ViewStyle.MUTED))
        } else {
            purgeButton.background = ViewStyle.background(ViewStyle.DANGER)
            purgeButton.setTextColor(Color.WHITE)
        }
        purgeCaption.text = if (deletable == 0) {
            ""
        } else {
            "${Bytes.format(bytes)} reclaimable · cannot be undone"
        }
        restoreAllButton.isEnabled = entries.isNotEmpty()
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

    /** Year included only when it differs from now, so an old entry is not "9 Dec". */
    private fun stamp(epochMs: Long): String {
        val then = java.util.Calendar.getInstance().apply { timeInMillis = epochMs }
        val now = java.util.Calendar.getInstance()
        val pattern = if (then.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR)) {
            "d MMM HH:mm"
        } else {
            "d MMM yyyy"
        }
        return SimpleDateFormat(pattern, Locale.US).format(Date(epochMs))
    }

    private companion object {
        /** Single source of truth lives in [Quarantine.RETENTION_MS]. */
        val RETENTION_DAYS: Long = Quarantine.RETENTION_MS / (24L * 60 * 60 * 1000)
        const val EXTRA_DEMO = "demo"
    }
}
