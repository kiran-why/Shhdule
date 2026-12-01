package org.example.rsreuwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.work.WorkManager
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.widgets.full_rows
import org.example.rsreuwidget.widgets.has_widgets
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.widgets.row_view
import org.example.rsreuwidget.workers.clock_work
import org.example.rsreuwidget.workers.request_refresh
import org.example.rsreuwidget.workers.schedule_periodic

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
			request_refresh(context)
		}
	}



	override fun onDisabled(context: Context) {
		if (!has_widgets(context)) WorkManager.getInstance(context).cancelUniqueWork(clock_work)
	}
}



class ScheduleWidget : BaseScheduleWidget()



class NextScheduleWidget : BaseScheduleWidget()



class ScheduleListService : RemoteViewsService() {
	override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
		private var rows: List<CharSequence> = emptyList()
		override fun onCreate() {}
		override fun onDataSetChanged() { rows = full_rows(applicationContext, snapshot(applicationContext), moscow_time()) }
		override fun onDestroy() { rows = emptyList() }
		override fun getCount(): Int = rows.size
		override fun getViewAt(position: Int): RemoteViews? = rows.getOrNull(position)?.let { row_view(applicationContext, it) }
		override fun getLoadingView(): RemoteViews? = null
		override fun getViewTypeCount(): Int = 2
		override fun getItemId(position: Int): Long = position.toLong()
		override fun hasStableIds(): Boolean = false
	}
}
