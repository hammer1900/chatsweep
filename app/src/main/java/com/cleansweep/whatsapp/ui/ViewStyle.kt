package com.cleansweep.whatsapp.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.Button
import android.widget.TextView

/**
 * The same palette as [Palette], for the plain-View screens.
 *
 * The deck and the quarantine screen predate the Compose theme and would
 * otherwise keep using the platform's default grey buttons, which is why they
 * looked like a different app.
 */
object ViewStyle {

    const val BACKGROUND = "#0F1113"
    const val SURFACE = "#171A1C"
    const val SURFACE_VARIANT = "#23282B"
    const val PRIMARY = "#9BE3B8"
    const val ON_PRIMARY = "#06251A"
    const val DANGER = "#B3261E"

    /** Danger *text* and outline. The fill is [DANGER]; this reads at 15 sp. */
    const val DANGER_TEXT = "#FF8A80"
    const val WARNING = "#F0C674"
    const val MUTED = "#A7B0AC"
    const val TEXT = "#E6EAE8"

    fun background(color: String, radiusDp: Float = 14f): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radiusDp)
        }

    fun outline(color: String, radiusDp: Float = 14f): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(dp(1.5f).toInt(), Color.parseColor(color))
            cornerRadius = dp(radiusDp)
        }

    /** Primary = filled mint. Danger = filled red. Otherwise neutral outlined. */
    fun button(
        context: Context,
        label: String,
        kind: Kind = Kind.NEUTRAL,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        minHeight = dp(48f).toInt()
        setPadding(dp(12f).toInt(), dp(10f).toInt(), dp(12f).toInt(), dp(10f).toInt())
        stateListAnimator = null

        when (kind) {
            Kind.PRIMARY -> {
                background = background(PRIMARY)
                setTextColor(Color.parseColor(ON_PRIMARY))
                typeface = Typeface.DEFAULT_BOLD
            }
            Kind.DANGER -> {
                background = background(DANGER)
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
            }
            Kind.NEUTRAL -> {
                background = outline("#3A4245")
                setTextColor(Color.parseColor(TEXT))
            }
            Kind.DANGER_OUTLINE -> {
                background = outline(DANGER)
                setTextColor(Color.parseColor(DANGER_TEXT))
            }
        }
        setOnClickListener { onClick() }
    }

    enum class Kind { PRIMARY, DANGER, DANGER_OUTLINE, NEUTRAL }

    /** Muted label above a value, small caps feel without shouting. */
    fun label(context: Context, text: String, color: String = MUTED, size: Float = 11f): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(Color.parseColor(color))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            letterSpacing = 0.06f
        }

    fun dp(value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value,
            android.content.res.Resources.getSystem().displayMetrics
        )
}
