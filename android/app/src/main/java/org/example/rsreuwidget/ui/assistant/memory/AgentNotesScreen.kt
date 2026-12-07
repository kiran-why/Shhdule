package org.example.rsreuwidget.ui

import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AgentNote
import org.example.rsreuwidget.ai.AgentNotes
import org.example.rsreuwidget.ai.AgentNoteMatch
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.typography_scale
import java.util.UUID

internal fun MainActivity.open_agent_notes() {
	val store = AgentNotes(this)
	val (dialog, panel) = makeup_dialog(tr(this, "Memory and subject instructions", "Память и инструкции по предметам", "Mémoire et consignes par matière"))
	panel.addView(text(tr(this, "Only manually saved entries are used. All trigger words must match the current question; matching entries may be sent to the AI provider. Never store passwords, keys or other secrets. Not used in Chat, Local search or web requests.", "Используются только записи, которые ты сохранил вручную. Все слова-триггеры должны совпасть с текущим вопросом; подходящие записи могут отправляться AI-провайдеру. Не сохраняй пароли, ключи и другие секреты. Не используются в обычном чате, локальном поиске и веб-запросах.", "Seules les entrées enregistrées manuellement sont utilisées. Tous les mots déclencheurs doivent correspondre à la question ; les entrées peuvent être envoyées au fournisseur IA. Ne stockez aucun secret. Non utilisées en Chat, recherche locale ou web."), 12f, muted))
	panel.addView(android.widget.CheckBox(this).apply {
		text = tr(this@open_agent_notes, "Enable cross-chat memory", "Включить память между чатами", "Activer la mémoire inter-chats")
		setTextColor(palette.primary); typeface = display_font; textSize = 13f * typography_scale(this@open_agent_notes, display_font)
		buttonTintList = android.content.res.ColorStateList.valueOf(palette.primary)
		isChecked = store.memory_enabled
		setOnCheckedChangeListener { _, checked -> store.memory_enabled = checked }
	})
	val notes = runCatching { store.read() }
	if (notes.isFailure) panel.addView(text(tr(this, "Could not decrypt notes. Existing data was not changed.", "Не удалось расшифровать записи. Существующие данные не изменены.", "Impossible de déchiffrer les notes. Données inchangées."), 12f, muted))
	else {
		for (subject in listOf(false, true)) {
			val title = if (subject) tr(this, "Subject instructions", "Инструкции по предметам", "Consignes par matière") else tr(this, "Memory", "Память", "Mémoire")
			panel.addView(text(title, 14f))
			panel.addView(menu_command(tr(this, "Add", "Добавить", "Ajouter")) { dialog.dismiss(); edit_agent_note(null, subject) })
			for (note in notes.getOrNull().orEmpty().filter { it.subject == subject }) {
				panel.addView(menu_command(note.trigger) { dialog.dismiss(); edit_agent_note(note, subject) })
				panel.addView(text(note.content, 12f, muted))
			}
		}
	}
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss(); open_rag_materials() })
	show_makeup_dialog(dialog, panel)
}

private fun MainActivity.edit_agent_note(note: AgentNote?, subject: Boolean) {
	val store = AgentNotes(this)
	val (dialog, panel) = makeup_dialog(tr(this, "Edit note", "Редактировать запись", "Modifier la note"))
	val trigger = add_makeup_input(panel, tr(this, "Exact trigger words", "Точные слова-триггеры", "Mots déclencheurs exacts"), note?.trigger.orEmpty(), emptyList())
	val content = add_makeup_input(panel, tr(this, "Content (may be sent to AI)", "Содержание (может отправляться AI)", "Contenu (peut être envoyé à l’IA)"), note?.content.orEmpty(), emptyList()).apply { setSingleLine(false); minLines = 4 }
	panel.addView(menu_command(tr(this, "Save and allow use", "Сохранить и разрешить использование", "Enregistrer et autoriser")) {
		val value = AgentNote(note?.id ?: UUID.randomUUID().toString(), trigger.text.toString().trim(), content.text.toString().trim(), subject)
		if (AgentNoteMatch.likely_secret(value.trigger + "\n" + value.content)) {
			content.error = tr(this, "Do not store secrets", "Не сохраняй секреты", "Ne stockez pas de secrets")
		} else if (runCatching { store.save(value) }.getOrDefault(false)) {
			dialog.dismiss(); open_agent_notes()
		} else content.error = tr(this, "Could not save; check length and trigger words", "Не удалось сохранить; проверь длину и слова-триггеры", "Échec ; vérifiez la longueur et les mots déclencheurs")
	})
	if (note != null) panel.addView(menu_command(tr(this, "Delete", "Удалить", "Supprimer")) {
		confirm_makeup_delete(note.trigger) {
			if (runCatching { store.delete(note.id) }.getOrDefault(false)) { dialog.dismiss(); open_agent_notes() }
			else Toast.makeText(this, tr(this, "Could not delete note", "Не удалось удалить запись", "Impossible de supprimer la note"), Toast.LENGTH_SHORT).show()
		}
	})
	panel.addView(menu_command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss(); open_agent_notes() })
	show_makeup_dialog(dialog, panel)
}
