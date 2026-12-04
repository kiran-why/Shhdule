package org.example.rsreuwidget.pets

import android.content.Context
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.today

private fun score_store(context: Context) = context.getSharedPreferences("heart_score", Context.MODE_PRIVATE)

internal fun heart_score(context: Context): Int {
	val store = score_store(context)
	return if (store.getString("week", "") == monday(today()).toString()) store.getInt("count", 0) else 0
}

internal fun record_heart(context: Context, amount: Int = 1): Int {
	val score = heart_score(context) + amount.coerceAtLeast(1)
	score_store(context).edit().putString("week", monday(today()).toString()).putInt("count", score).apply()
	return score
}
