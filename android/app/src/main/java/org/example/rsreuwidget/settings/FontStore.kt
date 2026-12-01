package org.example.rsreuwidget.settings

import android.content.Context
import android.graphics.Typeface

internal class FontStore(private val context: Context) {
	val names = listOf("System Mono", "JetBrains Mono", "GNU Unifont", "Fira Code")
	private val paths = listOf(null, "fonts/jetbrains_mono.ttf", "fonts/unifont.otf", "fonts/fira_code.ttf")
	private val cache = mutableMapOf<Int, Typeface>()



	fun saved(): Int = preferences(context).getInt("interface_font", 0).coerceIn(0, names.lastIndex)



	fun load(index: Int): Typeface = cache.getOrPut(index) {
		val path = paths[index]
		if (path == null) Typeface.MONOSPACE else try {
			Typeface.createFromAsset(context.assets, path)
		} catch (_: RuntimeException) {
			Typeface.MONOSPACE
		}
	}
}
