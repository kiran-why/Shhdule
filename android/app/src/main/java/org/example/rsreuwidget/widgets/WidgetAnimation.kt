package org.example.rsreuwidget.widgets

import android.content.Context
import android.widget.RemoteViews
import org.example.rsreuwidget.R
import org.example.rsreuwidget.themes.ScheduleTheme

internal fun bind_widget_animation(context: Context, views: RemoteViews, theme: ScheduleTheme): Boolean {
	val frames = when (theme.name) {
		"JUNGLE" -> intArrayOf(R.drawable.widget_jungle_frame_0, R.drawable.widget_jungle_frame_1, R.drawable.widget_jungle_frame_2, R.drawable.widget_jungle_frame_3)
		"AQUATIC" -> intArrayOf(R.drawable.widget_aquatic_frame_0, R.drawable.widget_aquatic_frame_1, R.drawable.widget_aquatic_frame_2, R.drawable.widget_aquatic_frame_3)
		"WINTER" -> intArrayOf(R.drawable.widget_winter_frame_0, R.drawable.widget_winter_frame_1, R.drawable.widget_winter_frame_2, R.drawable.widget_winter_frame_3)
		"SPACE" -> intArrayOf(R.drawable.widget_space_frame_0, R.drawable.widget_space_frame_1, R.drawable.widget_space_frame_2, R.drawable.widget_space_frame_3)
		"DESERT" -> intArrayOf(R.drawable.widget_desert_frame_0, R.drawable.widget_desert_frame_1, R.drawable.widget_desert_frame_2, R.drawable.widget_desert_frame_3)
		else -> return false
	}
	val ids = intArrayOf(R.id.widget_frame_0, R.id.widget_frame_1, R.id.widget_frame_2, R.id.widget_frame_3)
	val animation = RemoteViews(context.packageName, R.layout.widget_scene_animation)
	val opacity = org.example.rsreuwidget.settings.preferences(context).getInt("widget_opacity", 100).coerceIn(0, 100)
	for (index in ids.indices) {
		animation.setImageViewResource(ids[index], frames[index])
		animation.setInt(ids[index], "setImageAlpha", 255 * opacity / 100)
	}
	views.removeAllViews(R.id.widget_animation_host)
	views.addView(R.id.widget_animation_host, animation)
	return true
}
