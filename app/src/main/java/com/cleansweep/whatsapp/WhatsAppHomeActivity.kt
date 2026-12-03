package com.cleansweep.whatsapp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Gate 2 shell. Shows whether All Files Access is granted and, if it is, the
 * per-folder totals the scanner computed. No delete, no decisions.
 */
class WhatsAppHomeActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var result: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 72, 48, 48)
        }

        val title = TextView(this).apply {
            text = "ChatSweep"
            textSize = 28f
        }

        status = TextView(this).apply {
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }

        val scanButton = Button(this).apply {
            text = "Scan"
            setOnClickListener { scan() }
        }

        val grantButton = Button(this).apply {
            text = "All Files Access settings"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        result = TextView(this).apply {
            textSize = 13f
            setPadding(0, 32, 0, 0)
            typeface = android.graphics.Typeface.MONOSPACE
        }

        root.addView(title)
        root.addView(status)
        root.addView(scanButton)
        root.addView(grantButton)
        root.addView(result)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        val granted = Environment.isExternalStorageManager()
        status.text = if (granted) {
            "All Files Access: granted"
        } else {
            "All Files Access: NOT granted — scanning will return zeros"
        }
        if (granted) scan()
    }

    private fun scan() {
        result.text = "scanning…"
        val mediaRoot = WhatsAppStorage.mediaRoot(Environment.getExternalStorageDirectory())

        thread {
            val startedAt = System.currentTimeMillis()
            val totals = WhatsAppScanner(mediaRoot).scanAll()
            val elapsed = System.currentTimeMillis() - startedAt

            val text = buildString {
                append(String.format(Locale.US, "%-16s %10s %8s%n", "folder", "size", "files"))
                totals.sortedByDescending { it.bytes }.forEach { t ->
                    append(
                        String.format(
                            Locale.US, "%-16s %7.2f GB %8d%n",
                            t.folder.label, t.bytes / 1073741824.0, t.files
                        )
                    )
                }
                append(
                    String.format(
                        Locale.US, "%n%-16s %7.2f GB %8d%n",
                        "total",
                        totals.sumOf { it.bytes } / 1073741824.0,
                        totals.sumOf { it.files }
                    )
                )
                append(String.format(Locale.US, "%nscanned in %d ms", elapsed))
            }

            runOnUiThread { result.text = text }
        }
    }
}
