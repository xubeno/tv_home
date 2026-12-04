/* GPL-3.0-only. Native remote-control widgets for the separate TV client. */
package com.github.kr328.clash

import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.*

internal class TvUi(val context: Context) {
    val bg = 0xff1b1d20.toInt()
    val card = 0xff25272b.toInt()
    val popup = 0xff2d3031.toInt()
    val blue = 0xff4285ff.toInt()
    val white = 0xfff4f5f6.toInt()
    val muted = 0xffa4a7ad.toInt()
    val green = 0xff59d986.toInt()
    fun dp(value: Int) = (value * context.resources.displayMetrics.density + .5f).toInt()
    fun rounded(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    fun text(value: String, size: Float = 18f, color: Int = white) = TextView(context).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER_VERTICAL
        includeFontPadding = false
    }
    fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }
    fun heading(parent: LinearLayout, value: String) {
        parent.addView(text(value, 15f, muted), LinearLayout.LayoutParams(-1, dp(28)).apply { topMargin = dp(18) })
    }
    fun group(parent: LinearLayout) = column().also {
        it.background = rounded(card)
        parent.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }
    fun delayColor(delay: Int, focused: Boolean = false) = when (TvPolicy.latency(delay)) {
        TvPolicy.Latency.Unknown -> if (focused) 0xffe0e4eb.toInt() else muted
        TvPolicy.Latency.Fast -> if (focused) 0xffd0ffe3.toInt() else green
        TvPolicy.Latency.Medium -> if (focused) 0xffffedb8.toInt() else 0xfff0ca56.toInt()
        TvPolicy.Latency.Slow -> if (focused) 0xffffd4d4.toInt() else 0xffef7474.toInt()
    }
    class Row(val view: LinearLayout, val value: TextView, val mark: TextView, val name: TextView)
    fun row(label: String, value: String = "", detail: String = "", key: String = label,
            chevron: Boolean = false, checked: Boolean = false, delay: Int? = null,
            small: Boolean = false, base: Int = card, action: (() -> Unit)? = null): Row {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(if (small) 31 else if (detail.isEmpty()) 54 else 65)
            setPadding(dp(if (small) 12 else 24), dp(if (small) 5 else 11), dp(if (small) 10 else 22), dp(if (small) 5 else 11))
            tag = key; isFocusable = action != null; isFocusableInTouchMode = action != null
            background = rounded(base)
        }
        val name = text(label, if (small) 14f else 19f).apply {
            setSingleLine(true); ellipsize = TextUtils.TruncateAt.END; marqueeRepeatLimit = -1
        }
        val names = column().apply {
            addView(name, LinearLayout.LayoutParams(-1, -2))
            if (detail.isNotEmpty()) addView(text(detail, if (small) 11f else 13f, muted).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        }
        root.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
        val result = text(if (delay != null) TvPolicy.latencyText(delay) else value,
            if (small) 12f else 17f, if (delay != null) delayColor(delay) else muted)
        result.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        result.maxWidth = dp(if (small) 68 else 220)
        result.maxLines = 1
        result.ellipsize = TextUtils.TruncateAt.END
        root.addView(result, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12) })
        val mark = text(if (checked) "✓" else if (chevron) "›" else "", if (small) 18f else 25f,
            if (checked) green else muted)
        if (checked || chevron) root.addView(mark, LinearLayout.LayoutParams(dp(if (small) 19 else 27), -1).apply { marginStart = dp(8) })
        if (action != null) {
            root.setOnClickListener { action() }
            root.setOnFocusChangeListener { _, focused ->
                root.background = rounded(if (focused) blue else base)
                root.scaleX = if (focused && !small) 1.015f else 1f
                root.translationZ = if (focused) dp(2).toFloat() else 0f
                result.setTextColor(if (delay != null) delayColor(delay, focused) else if (focused) white else muted)
                mark.setTextColor(if (focused) white else if (checked) green else muted)
                name.ellipsize = if (focused) TextUtils.TruncateAt.MARQUEE else TextUtils.TruncateAt.END
                name.isSelected = focused
            }
        }
        return Row(root, result, mark, name)
    }
    fun add(parent: LinearLayout, row: Row, gap: Int = 0) {
        parent.addView(row.view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(gap) })
    }
    data class Choice(val label: String, val value: String = "", val checked: Boolean = false,
                      val delay: Int? = null, val select: () -> Unit, val longSelect: (() -> Unit)? = null)
    fun picker(items: List<Choice>, onClosed: () -> Unit = {}): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val list = ListView(context).apply {
            divider = null; dividerHeight = 0; setPadding(0, dp(7), 0, dp(7))
            clipToPadding = false; clipChildren = false; isVerticalScrollBarEnabled = true
            setSelector(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        var focus = items.indexOfFirst { it.checked }.coerceAtLeast(0)
        val adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int) = items[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, old: View?, parent: ViewGroup): View {
                val choice = items[position]
                return row(choice.label, choice.value, checked = choice.checked, delay = choice.delay,
                    base = if (position == focus) blue else popup).also { r ->
                    r.view.minimumHeight = dp(56)
                    r.view.isFocusable = false
                    r.name.ellipsize = if (position == focus) TextUtils.TruncateAt.MARQUEE else TextUtils.TruncateAt.END
                    r.name.isSelected = position == focus
                    r.value.setTextColor(if (choice.delay != null) delayColor(choice.delay, position == focus) else if (position == focus) white else muted)
                    r.mark.setTextColor(if (position == focus) white else if (choice.checked) green else muted)
                }.view
            }
        }
        list.adapter = adapter
        list.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (focus != position) { focus = position; adapter.notifyDataSetChanged() }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        list.setOnItemClickListener { _, _, position, _ -> dialog.dismiss(); items[position].select() }
        list.setOnItemLongClickListener { _, _, position, _ ->
            items[position].longSelect?.let { dialog.dismiss(); it(); true } ?: false
        }
        dialog.setContentView(list)
        dialog.setOnDismissListener { onClosed() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(rounded(popup, 13))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(.72f)
            setLayout(dp(250), minOf(dp(items.size * 56 + 14), (context.resources.displayMetrics.heightPixels * .70).toInt()))
            setGravity(Gravity.RIGHT or Gravity.CENTER_VERTICAL)
            attributes = attributes.apply { x = dp(72) }
        }
        list.setSelection(focus); list.requestFocus()
        return dialog
    }
}

internal class TvIcon(private val kind: Int, private val color: Int) : Drawable() {
    override fun draw(canvas: Canvas) {
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = this@TvIcon.color; style = Paint.Style.STROKE; strokeWidth = 1.7f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        when (kind) {
            0 -> {
                canvas.drawArc(2f, 4f, 22f, 22f, 218f, 104f, false, p)
                canvas.drawArc(6f, 8f, 18f, 20f, 218f, 104f, false, p)
                canvas.drawCircle(12f, 17f, 1.2f, p)
            }
            1 -> {
                canvas.drawLine(7f, 16f, 12f, 6f, p); canvas.drawLine(8f, 17f, 19f, 18f, p)
                canvas.drawCircle(6f, 18f, 2.2f, p); canvas.drawCircle(13f, 5f, 2.2f, p); canvas.drawCircle(20f, 18f, 2.2f, p)
            }
            2 -> {
                val path = Path().apply { moveTo(3f, 8f); lineTo(12f, 3f); lineTo(21f, 8f); lineTo(12f, 13f); close() }
                canvas.drawPath(path, p)
                canvas.drawLine(3f, 12f, 12f, 17f, p); canvas.drawLine(12f, 17f, 21f, 12f, p)
                canvas.drawLine(3f, 16f, 12f, 21f, p); canvas.drawLine(12f, 21f, 21f, 16f, p)
            }
            3 -> { canvas.drawCircle(12f, 12f, 8.3f, p); canvas.drawCircle(12f, 12f, 3.2f, p) }
            else -> {
                val path = Path().apply { moveTo(12f, 2f); lineTo(21f, 6f); lineTo(20f, 14f); quadTo(18f, 19f, 12f, 22f); quadTo(6f, 19f, 4f, 14f); lineTo(3f, 6f); close() }
                canvas.drawPath(path, p); canvas.drawLine(8f, 12f, 11f, 15f, p); canvas.drawLine(11f, 15f, 16f, 9f, p)
            }
        }
        canvas.restoreToCount(save)
    }
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
