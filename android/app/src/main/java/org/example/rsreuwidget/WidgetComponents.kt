package org.example.rsreuwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import org.example.rsreuwidget.widgets.widget_width
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.work.WorkManager
import org.example.rsreuwidget.schedule.display_snapshot
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.widgets.full_rows
import org.example.rsreuwidget.widgets.has_widgets
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.widgets.row_view
import org.example.rsreuwidget.widgets.WidgetRow
import org.example.rsreuwidget.widgets.widget_date
import org.example.rsreuwidget.widgets.widget_time
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.workers.clock_work
import org.example.rsreuwidget.workers.request_refresh
import org.example.rsreuwidget.workers.schedule_periodic

internal const val widget_day_action = "org.example.rsreuwidget.WIDGET_DAY"

internal const val refresh_action = "org.example.rsreuwidget.REFRESH"



abstract class BaseScheduleWidget : AppWidgetProvider() {
	override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
		render_widgets(context)
		schedule_periodic(context)
		request_refresh(context)
	}



	override fun onReceive(context: Context, intent: Intent) {
		super.onReceive(context, intent)
		if (intent.action == refresh_action) {
			render_widgets(context)
			request_refresh(context, monday(if (this is ScheduleWidget) widget_date(context) else today()))
		} else if (intent.action == widget_day_action && this is ScheduleWidget) {
			val step = intent.getIntExtra("step", 0).coerceIn(-1, 1)
			val date = if (step == 0) today() else widget_date(context).plusDays(step.toLong()).coerceIn(today().minusDays(7), today().plusDays(7))
			val editor = context.getSharedPreferences("widget_navigation", Context.MODE_PRIVATE).edit()
			if (step == 0 || date == today()) editor.remove("date") else editor.putString("date", date.toString())
			editor.apply()
			render_widgets(context)
			if (snapshot(context, date).lessons == null) request_refresh(context, monday(date))
		}
	}



	override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
		render_widgets(context)
	}



	override fun onDisabled(context: Context) {
		if (!has_widgets(context)) WorkManager.getInstance(context).cancelUniqueWork(clock_work)
	}
}



class ScheduleWidget : BaseScheduleWidget()



class NextScheduleWidget : BaseScheduleWidget()



class ScheduleListService : RemoteViewsService() {
	override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
		private var rows: List<WidgetRow> = emptyList()
		private val widget_id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
		override fun onCreate() {}
		override fun onDataSetChanged() { rows = widget_date(applicationContext).let { full_rows(applicationContext, display_snapshot(applicationContext, it), widget_time(it)) } }
		override fun onDestroy() { rows = emptyList() }
		override fun getCount(): Int = rows.size
		override fun getViewAt(position: Int): RemoteViews? = rows.getOrNull(position)?.let { row_view(applicationContext, it, widget_width(applicationContext, widget_id, true)) }
		override fun getLoadingView(): RemoteViews? = null
		override fun getViewTypeCount(): Int = 8
		override fun getItemId(position: Int): Long = position.toLong()
		override fun hasStableIds(): Boolean = false
	}
}
