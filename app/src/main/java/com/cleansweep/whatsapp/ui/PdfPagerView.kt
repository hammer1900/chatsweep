package com.cleansweep.whatsapp.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.cleansweep.whatsapp.PdfRender
import java.io.File
import kotlin.concurrent.thread

/**
 * A small page-by-page PDF surface shared by the deck viewer and Quarantine
 * preview. Renders one page at a time off the main thread; corrupt or
 * password-protected PDFs show a message instead of crashing.
 */
class PdfPagerView(context: Context, private val file: File) : LinearLayout(context) {

    private val image = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val pageText = TextView(context).apply {
        textSize = 12f
        typeface = android.graphics.Typeface.MONOSPACE
        setTextColor(Color.parseColor(ViewStyle.MUTED))
        gravity = Gravity.CENTER
    }
    private val prev = ViewStyle.button(context, "Prev", ViewStyle.Kind.NEUTRAL) {
        showPage(index - 1)
    }.apply { isEnabled = false }
    private val next = ViewStyle.button(context, "Next", ViewStyle.Kind.NEUTRAL) {
        showPage(index + 1)
    }.apply { isEnabled = false }

    private var pageCount = 0
    private var index = 0
    private var token = 0
    private var attached = false

    init {
        orientation = VERTICAL
        addView(image, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        val controls = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        controls.addView(prev)
        controls.addView(
            pageText,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                gravity = Gravity.CENTER
            }
        )
        controls.addView(next)
        addView(controls, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!attached) {
            attached = true
            load()
        }
    }

    private fun load() {
        pageText.text = "Loading…"
        thread {
            val count = PdfRender.pageCount(file)
            post {
                if (count <= 0) {
                    pageText.text = "Can't preview this PDF."
                    return@post
                }
                pageCount = count
                showPage(0)
            }
        }
    }

    private fun showPage(newIndex: Int) {
        if (pageCount == 0 || newIndex !in 0 until pageCount) return
        index = newIndex
        val myToken = ++token
        prev.isEnabled = index > 0
        next.isEnabled = index < pageCount - 1
        pageText.text = "${index + 1} / $pageCount"
        thread {
            val bitmap = PdfRender.renderPage(file, index)
            post {
                if (myToken != token) return@post
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                } else {
                    pageText.text = "Can't preview this PDF."
                }
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
