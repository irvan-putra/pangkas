package com.vanipy.pangkas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView

/** Small view builders, so a screen reads as rows instead of layout code. */
object Views {
    const val INK = 0xFF101418.toInt()
    const val MUTED = 0xFF5A6470.toInt()
    const val ACCENT = 0xFF2E7D32.toInt()
    const val DANGER = 0xFFB3261E.toInt()
    const val TRACK = 0xFFE6EAEE.toInt()
    const val RULE = 0xFFEDF0F3.toInt()

    fun text(context: Context, body: String, sizeSp: Float = 15f, color: Int = INK, bold: Boolean = false): TextView =
        TextView(context).apply {
            text = body
            textSize = sizeSp
            setTextColor(color)
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            includeFontPadding = false
        }

    fun button(context: Context, label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            setOnClickListener { onClick() }
        }

    fun bar(context: Context, fraction: Float, color: Int = ACCENT): View =
        FractionBar(context, fraction, color).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 4))
        }

    fun rule(context: Context): View =
        View(context).apply {
            setBackgroundColor(RULE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
        }

    /** A row with a size on the right: the shape most of the app uses. */
    fun statRow(context: Context, label: String, detail: String, size: String, fraction: Float?): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 10), 0, dp(context, 10))
        }
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(text(context, label, 15f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(text(context, size, 15f, INK, bold = true), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(top)
        if (detail.isNotEmpty()) {
            row.addView(text(context, detail, 12.5f, MUTED).apply { setPadding(0, dp(context, 2), 0, 0) })
        }
        if (fraction != null) {
            row.addView(bar(context, fraction).apply { setPadding(0, dp(context, 6), 0, 0) })
        }
        return row
    }

    /** A row you can tick, for choosing what to clear. */
    fun pickRow(
        context: Context,
        label: String,
        detail: String,
        size: String,
        checked: Boolean,
        onCheck: (Boolean) -> Unit,
        onOpen: (() -> Unit)?,
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 6), 0, dp(context, 6))
        }
        row.addView(CheckBox(context).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onCheck(value) }
        })
        val labels = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 4), 0, dp(context, 8), 0)
        }
        labels.addView(text(context, label, 15f))
        if (detail.isNotEmpty()) labels.addView(text(context, detail, 12.5f, MUTED))
        row.addView(labels, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(text(context, size, 14f, MUTED))
        if (onOpen != null) row.setOnClickListener { onOpen() }
        return row
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    /** A filled bar drawn by hand: a framework ProgressBar reads as an underline at this size. */
    @SuppressLint("ViewConstructor")
    class FractionBar(context: Context, fraction: Float, private val color: Int) : View(context) {
        private val share = fraction.coerceIn(0f, 1f)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val radius = height / 2f
            paint.color = TRACK
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
            if (share > 0f) {
                paint.color = color
                canvas.drawRoundRect(0f, 0f, width * share, height.toFloat(), radius, radius, paint)
            }
        }
    }
}
