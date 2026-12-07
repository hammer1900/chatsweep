package com.cleansweep.whatsapp.settings

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.cleansweep.whatsapp.decisions.DecisionStore
import com.cleansweep.whatsapp.decisions.DuplicateIndex
import com.cleansweep.whatsapp.decisions.Verdict
import com.cleansweep.whatsapp.ui.ViewStyle
import java.io.File

/**
 * One screen, two buttons' worth of control: see how many decisions the app is
 * holding, and forget them.
 *
 * Forgetting decisions touches no files. Trashed files stay in quarantine until
 * purged, and kept files were never moved in the first place.
 */
class SettingsActivity : Activity() {

    private lateinit var decisions: DecisionStore
    private lateinit var duplicates: DuplicateIndex
    private lateinit var stats: TextView
    private lateinit var notice: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        decisions = DecisionStore.shared(File(filesDir, "decisions.tsv"))
        duplicates = DuplicateIndex.shared(File(filesDir, "kept-hashes.tsv"))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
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

        root.addView(ViewStyle.button(this, "Forget all decisions", ViewStyle.Kind.DANGER_OUTLINE) {
            confirmForget()
        }, block())

        notice = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            setPadding(0, dp(8), 0, dp(20))
            visibility = TextView.GONE
        }
        root.addView(notice)

        root.addView(TextView(this).apply {
            text = "ChatSweep ${versionName()} · GPL-3.0 · no network, no analytics"
            textSize = 11f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val kept = decisions.count(Verdict.KEEP)
        val trashed = decisions.count(Verdict.TRASH)
        stats.text = "$kept kept · $trashed trashed · ${kept + trashed} decisions remembered"
    }

    private fun confirmForget() {
        val total = decisions.size()
        if (total == 0) {
            notice.text = "Nothing remembered yet."
            notice.visibility = TextView.VISIBLE
            return
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Forget $total decisions?")
            .setMessage(
                "Every file becomes reviewable again, including ones you kept. " +
                    "No file is deleted or moved. Nothing leaves quarantine.\n\n" +
                    "The duplicate badge also forgets which files you kept."
            )
            .setPositiveButton("Forget") { _, _ ->
                decisions.clear()
                duplicates.clear()
                refresh()
                notice.text = "Forgotten. Every file is back in the deck."
                notice.visibility = TextView.VISIBLE
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    private fun block() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
