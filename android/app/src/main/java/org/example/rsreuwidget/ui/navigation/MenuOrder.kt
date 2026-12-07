package org.example.rsreuwidget.ui

import android.view.Gravity
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr

internal val default_menu_order = default_menu_order_keys



internal fun MainActivity.menu_order(): List<String> =
	normalized_menu_order(preferences(this).getString("menu_item_order", null))



internal fun MainActivity.save_menu_order(order: List<String>): Boolean {
	val normalized = normalized_menu_order(order.joinToString("|"))
	return preferences(this).edit().putString("menu_item_order", normalized.joinToString("|")).commit()
}



internal fun MainActivity.edit_menu_order() {
	val order = menu_order().toMutableList()
	val names = menu_names()
	val (dialog, panel) = makeup_dialog(tr(this, "Menu order", "Порядок меню", "Ordre du menu"))
	panel.addView(text(tr(this,
		"Move items up or down. The order is applied to the main menu.",
		"Перемещай пункты вверх и вниз. Порядок применяется к главному меню.",
		"Déplacez les éléments vers le haut ou le bas. L’ordre est appliqué au menu principal."), 12f, muted))
	val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun refresh() {
		list.removeAllViews()
		for ((index, key) in order.withIndex()) {
			val line = row()
			line.addView(text(names.getValue(key), 13f), LinearLayout.LayoutParams(0, dp(40), 1f).apply {
				gravity = Gravity.CENTER_VERTICAL
			})
			line.addView(command(if (pixel_icons_enabled()) "▴" else "↑") {
				if (index > 0) {
					val previous = order[index - 1]
					order[index - 1] = order[index]
					order[index] = previous
					refresh()
				}
			}.apply { isEnabled = index > 0 }, LinearLayout.LayoutParams(dp(40), dp(40)))
			line.addView(command(if (pixel_icons_enabled()) "▾" else "↓") {
				if (index < order.lastIndex) {
					val next = order[index + 1]
					order[index + 1] = order[index]
					order[index] = next
					refresh()
				}
			}.apply { isEnabled = index < order.lastIndex }, LinearLayout.LayoutParams(dp(40), dp(40)))
			list.addView(line)
		}
	}
	refresh()
	panel.addView(list)
	panel.addView(menu_command(tr(this, "Save order", "Сохранить порядок", "Enregistrer l’ordre")) {
		if (save_menu_order(order)) dialog.dismiss()
	})
	panel.addView(menu_command(tr(this, "Restore default order", "Вернуть порядок по умолчанию", "Rétablir l’ordre par défaut")) {
		order.clear()
		order.addAll(default_menu_order)
		refresh()
	})
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
}
