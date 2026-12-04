package org.example.rsreuwidget.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import org.example.rsreuwidget.settings.FontStore
import org.example.rsreuwidget.themes.schedule_theme
import kotlin.math.roundToInt

internal fun widget_width(context: Context, id: Int, full: Boolean): Int =
	AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
		.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, if (full) 250 else 180)
		.coerceIn(if (full) 150 else 130, 500)



internal class WidgetText(private val context: Context) {
	private val metrics = context.resources.displayMetrics
	private val fonts = FontStore(context)
	private val index = fonts.saved()
	private val system = schedule_theme(context).system_font
	private val font = if (system) Typeface.SANS_SERIF else fonts.load(index)
	private val scale = org.example.rsreuwidget.settings.typography_scale(context, font)
	private val custom = !system && index != 0 && font != Typeface.MONOSPACE



	fun bind(views: RemoteViews, text_id: Int, image_id: Int, value: CharSequence, size: Float, color: Int,
		width: Int, lines: Int, centered: Boolean = false, action: android.app.PendingIntent? = null) {
		views.setTextViewText(text_id, value)
		views.setTextColor(text_id, color)
		views.setTextViewTextSize(text_id, TypedValue.COMPLEX_UNIT_SP, size * scale)
		views.setViewVisibility(text_id, if (custom) View.GONE else View.VISIBLE)
		views.setViewVisibility(image_id, if (custom) View.VISIBLE else View.GONE)
		if (action != null) {
			views.setOnClickPendingIntent(text_id, action)
			views.setOnClickPendingIntent(image_id, action)
		}
		if (!custom) return

		// The launcher inflates RemoteViews in a restricted context; draw asset fonts here.
		val density = metrics.density
		val width_px = (width.coerceIn(12, 500) * density).roundToInt().coerceAtLeast(1)
		val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
			typeface = font
			textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size * scale, metrics)
			this.color = color
		}
		val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width_px)
			.setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
			.setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
		val bitmap = Bitmap.createBitmap(width_px, layout.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
		bitmap.density = metrics.densityDpi
		layout.draw(Canvas(bitmap))
		views.setImageViewBitmap(image_id, bitmap)
		views.setContentDescription(image_id, value.toString())
	}
}
