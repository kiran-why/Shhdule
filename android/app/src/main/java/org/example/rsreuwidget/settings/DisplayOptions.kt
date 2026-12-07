package org.example.rsreuwidget.settings

import android.content.Context
import org.example.rsreuwidget.pets.available_extra_pets

internal fun text_scale(context: Context): Float = preferences(context).getInt("text_scale", 100).coerceIn(85, 125) / 100f
internal fun cats_enabled(context: Context) = org.example.rsreuwidget.themes.schedule_theme(context).cat_height > 0 && preferences(context).getBoolean("cats_enabled", true)
internal fun sounds_enabled(context: Context) = preferences(context).getBoolean("sounds_enabled", true)
internal fun cat_chaos_enabled(context: Context): Boolean {
	return org.example.rsreuwidget.themes.schedule_theme(context).name == "SOFTPAW" && preferences(context).getBoolean("heart_catch_chaos", false)
}
internal fun background_enabled(context: Context) = preferences(context).getBoolean("background_enabled", org.example.rsreuwidget.themes.schedule_theme(context).let { it.background_image != null || it.name in listOf("JUNGLE","AQUATIC","WINTER","SPACE","DESERT") })
internal fun cat_choice(context: Context): Int {
	val saved = preferences(context).getInt("cat_choice", 0)
	val choice = if (saved == 15) 14 else saved
	return if (choice in 0..7 || choice == 16 || available_extra_pets(context).any { it.id == choice }) choice else 0
}
internal fun finished_policy(context: Context) = preferences(context).getInt("finished_policy", 0).coerceIn(0, 2)
internal fun launch_screen(context: Context) = preferences(context).getInt("launch_screen", 0).coerceIn(0, 3)



internal fun resolved_cat_choice(choice: Int, softpaw: Boolean): Int =
	if (choice == 0) (if (softpaw) 7 else 2) else choice



internal fun widget_cards_enabled(context: Context) = preferences(context).getBoolean("widget_cards_enabled", true)
internal fun widget_class_stripe_enabled(context: Context) = preferences(context).getBoolean("widget_class_stripe_enabled", false)
internal fun widget_pets_enabled(context: Context) = preferences(context).getBoolean("widget_pets_enabled", false)
internal fun widget_animation_enabled(context: Context) = preferences(context).getBoolean("widget_animation_enabled", false)
