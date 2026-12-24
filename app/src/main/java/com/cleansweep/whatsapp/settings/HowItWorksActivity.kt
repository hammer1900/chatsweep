package com.cleansweep.whatsapp.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.cleansweep.whatsapp.ui.Insets
import com.cleansweep.whatsapp.ui.ViewStyle

/**
 * What the app does, shown once on a new install and always from Settings.
 *
 * The point is the safety model: a keep is a lease, a trash waits three days in
 * quarantine, and the only irreversible action on media is the purge. It repeats
 * the two promises the app can keep — one permission, no network — and makes no
 * claim about data leaving the phone, because Open-with and a feedback draft the
 * user sends both involve other apps.
 *
 * The seen flag is written on Start and on Back (finish), not on a rotation or
 * a trip to the home screen: turning the phone must not swallow the one-time
 * explanation.
 */
class HowItWorksActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(16))
            setBackgroundColor(Color.parseColor(ViewStyle.BACKGROUND))
        }

        root.addView(TextView(this).apply {
            text = "How it works"
            textSize = 30f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "Four steps. Nothing moves until you decide."
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, dp(8), 0, dp(24))
        })

        step(root, 1, "Look", "The X-ray ranks WhatsApp's folders by size. It reads " +
            "media and never moves it. Cache folders can be cleared, after a " +
            "confirmation.")
        step(root, 2, "Review", "One file at a time. Drag left to trash, drag right to " +
            "keep, tap to play — or use the buttons. A keep is a lease: the file stays " +
            "where it is and is not asked about again for 90 days.")
        step(root, 3, "Trash", "A trashed file goes to quarantine for 3 days. After " +
            "that it is deleted for good the next time you open or return to " +
            "ChatSweep. You can restore it until then.")
        step(root, 4, "Delete for good", "Deleting for good is the only irreversible " +
            "action you start. Quarantine also deletes itself 3 days after a trash, " +
            "so restore before then. Clearing cache is irreversible too, but cache " +
            "is regenerable.")

        root.addView(TextView(this).apply {
            text = "No internet permission. No accounts."
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            setPadding(0, dp(8), 0, dp(8))
        })
        root.addView(TextView(this).apply {
            text = "Feedback is a draft in your mail app, and it carries no filenames, " +
                "paths or media. Nothing is sent until you press send. A file leaves " +
                "ChatSweep only if you open it in another app."
            textSize = 12f
            setTextColor(Color.parseColor(ViewStyle.MUTED))
            setPadding(0, 0, 0, dp(24))
        })

        root.addView(ViewStyle.button(this, "Start", ViewStyle.Kind.PRIMARY) {
            markSeen(this)
            finish()
        }, ViewGroup.LayoutParams.MATCH_PARENT, dp(52))

        Insets.edgeToEdge(this, root)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun step(root: LinearLayout, number: Int, title: String, body: String) {
        root.addView(TextView(this).apply {
            text = "$number · $title"
            textSize = 16f
            setTextColor(Color.parseColor(ViewStyle.PRIMARY))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(10), 0, dp(3))
        })
        root.addView(TextView(this).apply {
            text = body
            textSize = 13f
            setTextColor(Color.parseColor(ViewStyle.TEXT))
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, 0, 0, dp(10))
        })
    }

    override fun onPause() {
        super.onPause()
        // Back sets isFinishing; a rotation or Home does not.
        if (isFinishing) markSeen(this)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val PREFS = "onboarding"
        private const val SEEN = "seen_how_v1"

        fun seen(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(SEEN, false)

        fun markSeen(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(SEEN, true)
                .commit()
        }

        fun intent(context: Context): Intent =
            Intent(context, HowItWorksActivity::class.java)
    }
}
