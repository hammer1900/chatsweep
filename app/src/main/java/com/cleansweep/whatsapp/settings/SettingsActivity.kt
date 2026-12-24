package com.cleansweep.whatsapp.settings

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.cleansweep.whatsapp.OpenActions
import com.cleansweep.whatsapp.RepoNudge
import com.cleansweep.whatsapp.RepoNudgeStore
import com.cleansweep.whatsapp.ScanState
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.decisions.Verdict
import com.cleansweep.whatsapp.diagnostics.AppInfo
import com.cleansweep.whatsapp.diagnostics.Feedback
import com.cleansweep.whatsapp.ui.Insets
import com.cleansweep.whatsapp.ui.Plurals
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File
import kotlin.concurrent.thread

/**
 * Decisions and feedback: see how many decisions the app is holding, forget
 * them, and send a diagnostics draft.
 *
 * Forgetting decisions touches no files. Trashed files stay in quarantine until
 * purged, and kept files were never moved in the first place.
 */
class SettingsActivity : Activity() {

    private lateinit var decisions: DecisionStore
    private lateinit var duplicates: DuplicateIndex
    private lateinit var stats: TextView
    private lateinit var notice: TextView
    private lateinit var feedbackButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        decisions = DecisionStore.shared(File(filesDir, "decisions.tsv"))
        duplicates = DuplicateIndex.shared(File(filesDir, "kept-hashes.tsv"))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(16))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        root.addView(TextView(this).apply {
            text = "Settings"
            textSize = 30f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        stats = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(10), 0, 0)
        }
        root.addView(stats)

        root.addView(TextView(this).apply {
            text = "A keep is a lease: the file stays put and the deck hides it for " +
                "90 days. Forgetting decisions brings everything back into the deck. " +
                "It does not delete or restore any file."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(14), 0, dp(20))
        })

        root.addView(ViewStyle.button(this, "How it works", ViewStyle.Kind.NEUTRAL) {
            startActivity(HowItWorksActivity.intent(this@SettingsActivity))
        }, block())

        root.addView(ViewStyle.button(this, "ChatSweep on Discord", ViewStyle.Kind.NEUTRAL) {
            if (!OpenActions.openUrlOrCopy(this@SettingsActivity, OpenActions.DISCORD_URL)) {
                notice.text = "No browser found. Discord link copied."
                notice.visibility = TextView.VISIBLE
            }
        }, block())
        root.addView(TextView(this).apply {
            text = "Needs a Discord account. Don't post screenshots of your files or " +
                "chats. Opens in your browser or Discord app; ChatSweep itself has no " +
                "network access."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(4), 0, dp(16))
        })

        root.addView(ViewStyle.button(this, "Star ChatSweep on GitHub", ViewStyle.Kind.NEUTRAL) {
            val now = System.currentTimeMillis()
            RepoNudgeStore.save(
                this@SettingsActivity,
                RepoNudge.finished(RepoNudgeStore.load(this@SettingsActivity, now), now)
            )
            if (!OpenActions.openUrlOrCopy(this@SettingsActivity, RepoNudge.REPO_URL)) {
                notice.text = "No browser found. GitHub link copied."
                notice.visibility = TextView.VISIBLE
            }
        }, block())
        root.addView(TextView(this).apply {
            text = "ChatSweep is free and open source. A star helps others find it."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(4), 0, dp(16))
        })

        root.addView(ViewStyle.button(this, "Forget all decisions", ViewStyle.Kind.DANGER_OUTLINE) {
            confirmForget()
        }, block())

        feedbackButton = ViewStyle.button(this, "Send feedback", ViewStyle.Kind.NEUTRAL) {
            prepareFeedback()
        }
        root.addView(feedbackButton, block())
        root.addView(TextView(this).apply {
            text = "Nothing is sent until you press send in your mail app. " +
                "ChatSweep has no internet permission."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(4), 0, dp(16))
        })

        notice = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            setPadding(0, dp(8), 0, dp(20))
            visibility = TextView.GONE
        }
        root.addView(notice)

        root.addView(TextView(this).apply {
            val (name, _) = AppInfo.version(this@SettingsActivity)
            text = "ChatSweep $name · GPL-3.0 · no network, no analytics"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
        })

        Insets.edgeToEdge(this, root)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val kept = decisions.count(Verdict.KEEP)
        val trashed = decisions.count(Verdict.TRASH)
        stats.text = "$kept kept · $trashed trashed · " +
            "${Plurals.decisions(kept + trashed)} remembered"
    }

    private fun confirmForget() {
        val total = decisions.size()
        if (total == 0) {
            notice.text = "Nothing remembered yet."
            notice.visibility = TextView.VISIBLE
            return
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Forget ${Plurals.decisions(total)}?")
            .setMessage(
                "Every file becomes reviewable again, including ones you kept. " +
                    "No file is deleted or moved. Nothing leaves quarantine.\n\n" +
                    "The duplicate badge also forgets which files you kept."
            )
            .setPositiveButton("Forget") { _, _ ->
                decisions.clear()
                duplicates.clear()
                ScanState.markDirty(this@SettingsActivity)
                refresh()
                notice.text = "Forgotten. Every file is back in the deck."
                notice.visibility = TextView.VISIBLE
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun prepareFeedback() {
        feedbackButton.isEnabled = false
        feedbackButton.text = "Preparing…"
        thread {
            val report = runCatching { Feedback.report(this) }
                .getOrElse { "Could not build diagnostics." }
            runOnUiThread {
                feedbackButton.isEnabled = true
                feedbackButton.text = "Send feedback"
                showPreview(report)
            }
        }
    }

    private fun showPreview(report: String) {
        val body = TextView(this).apply {
            text = report
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val (name, _) = AppInfo.version(this)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Send feedback?")
            .setView(ScrollView(this).apply { addView(body) })
            .setPositiveButton("Send by email", null)
            .setNeutralButton("Copy", null)
            .setNegativeButton("Close", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val launched = runCatching {
                    startActivity(Feedback.mailIntent("ChatSweep $name feedback", report))
                }.isSuccess
                if (launched) {
                    dialog.dismiss()
                } else {
                    notice.text = "No email app found. Use Copy instead."
                    notice.visibility = TextView.VISIBLE
                }
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("ChatSweep diagnostics", report)
                )
                notice.text = "Diagnostics copied."
                notice.visibility = TextView.VISIBLE
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun block() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
