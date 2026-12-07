package org.example.rsreuwidget.ui

import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AiChatStore
import org.example.rsreuwidget.ai.AiPersona
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.ai_persona_name(persona: AiPersona): String = when (persona) {
	AiPersona.NORMAL -> tr(this, "Normal", "Обычный", "Normal")
	AiPersona.EGOISM -> tr(this, "Max Stirner", "Макс Штирнер", "Max Stirner")
	AiPersona.AKSHUALLY -> tr(this, "Technical pedant", "Технический душнила", "Pédant technique")
	AiPersona.STALLMAN -> tr(this, "Free software advocate", "Ричард Столлман", "Défenseur du logiciel libre")
	AiPersona.SOCRATES -> tr(this, "Socrates", "Сократ", "Socrate")
	AiPersona.STRICT -> tr(this, "Strict teacher", "Строгий преподаватель", "Professeur strict")
}



internal fun MainActivity.open_ai_commands() {
	if (ai_chat_busy || ai_attachment_busy) return
	val store = AiChatStore(this)
	val active = store.persona(store.ensure_current())
	val (dialog, panel) = makeup_dialog(tr(this, "Personality modes", "Режимы личности", "Modes de personnalité"))
	for (persona in AiPersona.entries) {
		val label = persona.command + " — " + ai_persona_name(persona) + if (active == persona) " ✓" else ""
		panel.addView(menu_command(label) {
			dialog.dismiss()
			run_ai_local_command(persona.command)
		})
	}
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.run_ai_local_command(value: String): Boolean {
	val command = value.trim().split(Regex("\\s+"), limit = 2).firstOrNull().orEmpty().lowercase(java.util.Locale.ROOT)
	if (!command.startsWith('/')) return false
	if (ai_chat_busy || ai_attachment_busy) return true
	if (command in setOf("/help", "/commands")) {
		open_ai_commands()
		return true
	}
	val persona = AiPersona.from_command(command)
	if (persona == null) {
		Toast.makeText(this, tr(this, "Unknown command. Use /help.", "Неизвестная команда. Используй /help.", "Commande inconnue. Utilisez /help."), Toast.LENGTH_SHORT).show()
		return true
	}
	val store = AiChatStore(this)
	if (store.set_persona(store.ensure_current(), persona)) {
		Toast.makeText(this, ai_persona_name(persona), Toast.LENGTH_SHORT).show()
	} else {
		Toast.makeText(this, tr(this, "Could not save the mode", "Не удалось сохранить режим", "Impossible d’enregistrer le mode"), Toast.LENGTH_SHORT).show()
	}
	return true
}
