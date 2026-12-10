package org.example.rsreuwidget.ui

import android.content.Intent
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.DateFormat
import java.util.Date
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.journal.AttestationSnapshot
import org.example.rsreuwidget.journal.JournalFormatException
import org.example.rsreuwidget.journal.JournalAccessException
import org.example.rsreuwidget.journal.JournalLoginException
import org.example.rsreuwidget.journal.attestation_url
import org.example.rsreuwidget.settings.tr



private fun MainActivity.attestation_visible(): Boolean = !isFinishing && !isDestroyed && campus.page == CampusPage.ATTESTATION  && !settings_open && terminal_screen == null



private fun MainActivity.load_attestation(login: String? = null, password: String? = null, remember: Boolean = true) {
	val state = campus.attestation
	if (state.loading || campus.portal_library_loading) return
	val signing_in = login != null && password != null
	val tab = campus.journal_tab.coerceIn(0, 1)
	campus.journal_tab = tab
	state.attempted[tab] = true
	state.loading = true
	state.error = null
	if (signing_in) {
		campus.portal_materials = emptyList()
		campus.portal_library_attempted = false
		campus.portal_library_signed_in = false
		campus.portal_library_error = null
		state.snapshot = null
		state.marks_snapshot = null
		state.attempted[1 - tab] = false
		state.signed_in = false
		state.selected = 0
	}
	if (attestation_visible()) runCatching { render_schedule() }

	val operation = Runnable {
		val result = runCatching {
			if (signing_in) {
				state.repository.clear()
				state.repository.login(login!!, password!!, remember, tab == 1)
			} else state.repository.refresh(tab == 1)
		}
		runOnUiThread {
			if (isDestroyed || isFinishing) return@runOnUiThread
			state.loading = false
			val snapshot = result.getOrNull()
			if (snapshot != null) {
				snapshot.attestation?.let { data ->
					val old_title = state.snapshot?.semesters?.getOrNull(state.selected)?.title
					state.snapshot = data
					state.selected = data.semesters.indexOfFirst { it.title == old_title }.takeIf { it >= 0 } ?: data.selected
				}
				snapshot.marks?.let { data ->
					val old_title = state.marks_snapshot?.semesters?.getOrNull(state.marks_selected)?.title
					state.marks_snapshot = data
					state.marks_selected = data.semesters.indexOfFirst { it.title == old_title }.takeIf { it >= 0 } ?: data.selected
				}
				state.signed_in = true
				if (state.repository.remember_failed) state.error = tr(this, "Signed in, but secure sign-in could not be saved.", "Вход выполнен, но не удалось сохранить данные для автоматического входа.", "Connexion réussie, mais l’enregistrement sécurisé a échoué.")
			} else {
				val failure = result.exceptionOrNull()
				if (failure is JournalLoginException) {
					campus.portal_materials = emptyList()
					campus.portal_library_signed_in = false
					campus.portal_library_attempted = false
					state.signed_in = false
					state.snapshot = null
					state.marks_snapshot = null
				}
				state.error = when (failure) {
					is JournalLoginException -> tr(this, "Sign-in failed or session expired. Sign in again.", "Не удалось войти или сессия истекла. Войдите снова.", "Connexion refusée ou session expirée. Reconnectez-vous.")
					is JournalFormatException -> tr(this, "Unexpected portal format. Results were not updated.", "Неизвестный формат портала. Результаты не обновлены.", "Format du portail inattendu. Результats non actualisés.")
					is JournalAccessException -> tr(this, "The portal denied access (HTTP 403). Saved sign-in was kept; check VPN or try later.", "Портал запретил доступ (HTTP 403). Данные входа сохранены; проверь VPN или попробуй позже.", "Le portail a refusé l’accès (HTTP 403). Les identifiants sont conservés ; vérifiez le VPN ou réessayez plus tard.")
					else -> org.example.rsreuwidget.settings.schedule_retry_hint(this)
				}
			}
			if (attestation_visible() || campus.page == CampusPage.LIBRARY && !settings_open && terminal_screen == null) {
				try {
					render_schedule()
				} catch (_: Exception) {
					state.loading = false
					state.error = tr(this, "The journal could not be displayed. The saved results were kept.", "Не удалось отобразить журнал. Сохранённые результаты не удалены.", "Impossible d’afficher le journal. Les résultats enregistrés sont conservés.")
					content.addView(text(state.error.orEmpty(), 13f, muted))
				}
			}
		}
	}
	if (runCatching { campus.executor.execute(operation) }.isFailure) {
		state.loading = false
		state.error = tr(this, "Journal request could not be started. Reopen the section and retry.", "Не удалось запустить запрос журнала. Открой раздел заново и повтори.", "La requête du journal n’a pas pu démarrer. Rouvrez la rubrique et réessayez.")
		if (attestation_visible()) runCatching { render_schedule() }
	}
}


internal fun MainActivity.university_login(parent: LinearLayout = content, on_login: (String, String) -> Unit) {
	parent.addView(text(tr(this, "Sign in to RSREU", "Авторизация РГРТУ", "Connexion au portail"), 17f).apply { gravity = Gravity.CENTER })
	parent.addView(View(this), LinearLayout.LayoutParams(-1, dp(8)))
	val login = settings_input("").apply {
		imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
		hint = tr(this@university_login, "Login", "Логин", "Identifiant")
		setHintTextColor(muted)
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
		isSaveEnabled = false
		importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
	}
	val password = settings_input("").apply {
		hint = tr(this@university_login, "Password", "Пароль", "Mot de passe")
		setHintTextColor(muted)
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
		typeface = display_font
		isSaveEnabled = false
		importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
	}
	parent.addView(login, LinearLayout.LayoutParams(-1, dp(44)))
	parent.addView(View(this), LinearLayout.LayoutParams(-1, dp(8)))
	parent.addView(password, LinearLayout.LayoutParams(-1, dp(44)))
	parent.addView(command(tr(this, "Sign in", "Войти", "Connexion")) {
		val username = login.text.toString().trim()
		val secret = password.text.toString()
		if (username.isBlank() || secret.isEmpty()) {
			Toast.makeText(this, tr(this, "Enter login and password", "Введите логин и пароль", "Saisissez vos identifiants"), Toast.LENGTH_SHORT).show()
			return@command
		}
		password.text.clear()
		getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(password.windowToken, 0)
		on_login(username, secret)
	})
	parent.addView(text(tr(this,
		"After sign-in, your credentials are encrypted with Android Keystore on this device. Shhdule will renew the portal session automatically. Sign out to remove them.",
		"После входа логин и пароль сохраняются в зашифрованном виде через Android Keystore на этом устройстве. Shhdule будет автоматически обновлять сессию портала. Нажми «Выйти», чтобы удалить сохранённые данные.",
		"Après connexion, vos identifiants sont chiffrés avec Android Keystore sur cet appareil. Shhdule renouvelle automatiquement la session. Déconnectez-vous pour les supprimer."), 12f, muted))
}


private fun MainActivity.grade_color(grade: Int?): Int = when (grade) {
	0 -> if (palette.light_system_bars) 0xFFB3261E.toInt() else 0xFFEF7777.toInt()
	1 -> if (palette.light_system_bars) 0xFF8A6100.toInt() else 0xFFEAC56C.toInt()
	2 -> if (palette.light_system_bars) 0xFF28733D.toInt() else 0xFF81C784.toInt()
	else -> muted
}



private fun MainActivity.month_label(value: String): String = when (value.lowercase()) {
	"январь" -> tr(this, "Jan", "Янв", "Jan")
	"февраль" -> tr(this, "Feb", "Фев", "Fév")
	"март" -> tr(this, "Mar", "Мар", "Mar")
	"апрель" -> tr(this, "Apr", "Апр", "Avr")
	"май" -> tr(this, "May", "Май", "Mai")
	"июнь" -> tr(this, "Jun", "Июн", "Juin")
	"июль" -> tr(this, "Jul", "Июл", "Juil")
	"август" -> tr(this, "Aug", "Авг", "Aoû")
	"сентябрь" -> tr(this, "Sep", "Сен", "Sep")
	"октябрь" -> tr(this, "Oct", "Окт", "Oct")
	"ноябрь" -> tr(this, "Nov", "Ноя", "Nov")
	"декабрь" -> tr(this, "Dec", "Дек", "Déc")
	else -> value
}



private fun MainActivity.attestation_table(snapshot: AttestationSnapshot) {
	val state = campus.attestation
	val semester = snapshot.semesters.getOrNull(state.selected) ?: return
	val navigation = row()
	val prev = command(navigation_marker(this, false)) {
		if (state.selected > 0) { state.selected--; render_schedule() }
	}.apply { isEnabled = state.selected > 0; alpha = if (isEnabled) 1f else 0.3f }
	val next = command(navigation_marker(this, true)) {
		if (state.selected < snapshot.semesters.lastIndex) { state.selected++; render_schedule() }
	}.apply { isEnabled = state.selected < snapshot.semesters.lastIndex; alpha = if (isEnabled) 1f else 0.3f }
	navigation.addView(prev, LinearLayout.LayoutParams(dp(42), -2))
	cell(navigation, text(semester.title, 13f).apply { gravity = Gravity.CENTER })
	navigation.addView(next, LinearLayout.LayoutParams(dp(42), -2))
	content.addView(navigation)
	if (snapshot.partial) content.addView(text(tr(this, "Some semesters could not be mapped safely.", "Не все семестры удалось однозначно определить.", "Certains semestres n’ont pas pu être identifiés."), 12f, muted))
	fun add_row(name: String, values: List<TextView>) {
		val line = row()
		cell(line, text(name, 12f).apply { setPadding(0, dp(7), dp(4), dp(7)) }, 3f)
		for (value in values) cell(line, value)
		content.addView(line)
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}
	add_row(tr(this, "Discipline", "Дисциплина", "Discipline"), semester.months.map { month -> text(month_label(month), 11f, muted).apply { gravity = Gravity.CENTER } })
	for (entry in semester.rows) {
		add_row(entry.discipline, entry.grades.map { grade -> text(grade?.toString() ?: "—", 14f, grade_color(grade)).apply { gravity = Gravity.CENTER } })
	}
	if (semester.rows.isEmpty()) content.addView(text(tr(this, "No results published", "Результаты не опубликованы", "Aucun résultat publié"), 13f, muted))
	section_gap(8)
	val legend = row()
	for (grade in 0..2) {
		val label = when (grade) {
			0 -> tr(this, "Poor", "Плохо", "Insuffisant")
			1 -> tr(this, "Fair", "Средне", "Passable")
			else -> tr(this, "Good", "Хорошо", "Bien")
		}
		cell(legend, text("$grade — $label", 11f, grade_color(grade)).apply { gravity = Gravity.CENTER })
	}
	content.addView(legend)
	content.addView(text(tr(this, "Updated: ", "Обновлено: ", "Actualisé : ") + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(snapshot.fetched_at)), 12f, muted))
}



internal fun MainActivity.render_attestation() {
	try {
		render_attestation_content()
	} catch (_: Exception) {
		val state = campus.attestation
		state.loading = false
		state.error = tr(this, "The journal could not be displayed. Your saved login and previous results were kept.",
			"Не удалось отобразить журнал. Сохранённые данные входа и предыдущие результаты сохранены.",
			"Impossible d’afficher le journal. Vos identifiants et les résultats précédents sont conservés.")
		content.addView(text(state.error.orEmpty(), 13f, muted))
	}
}



private fun MainActivity.render_attestation_content() {
	val state = campus.attestation
	val tab = campus.journal_tab.coerceIn(0, 1)
	campus.journal_tab = tab
	if (campus.portal_library_loading) {
		content.addView(text(tr(this, "Connecting to university…", "Подключение к РГРТУ…", "Connexion à l’université…"), 13f, muted))
		return
	}
	if (!state.attempted[tab] && !state.loading && (state.signed_in || state.repository.has_remembered_session())) {
		load_attestation()
		return
	}
	state.error?.let { content.addView(text(it, 13f, muted)) }
	if (state.loading) {
		content.addView(text(tr(this, "Loading journal…", "Загрузка журнала…", "Chargement du journal…"), 13f, muted))
		if (tab == 0) state.snapshot?.let { attestation_table(it) }
		else state.marks_snapshot?.let { marks_table(it) }
		return
	}
	val has_saved_login = state.repository.has_remembered_session()
	if (!state.signed_in && !has_saved_login) university_login { username, password -> load_attestation(username, password, true) }
	else if (!state.signed_in) content.addView(text(tr(this,
		"Saved sign-in is available. Shhdule will retry automatically when the portal is reachable.",
		"Данные для входа сохранены. Shhdule повторит авторизацию автоматически, когда портал станет доступен.",
		"Les identifiants sont enregistrés. Shhdule réessaiera automatiquement lorsque le portail sera accessible."), 12f, muted))
	section_gap(8)
	if (tab == 0) state.snapshot?.let { attestation_table(it) }
	else state.marks_snapshot?.let { marks_table(it) }
}


internal fun MainActivity.university_sign_out() {
	val state = campus.attestation
	if (state.loading || campus.portal_library_loading || campus.downloading) return
	state.repository.clear()
	campus.portal_materials = emptyList()
	campus.portal_library_attempted = false
	campus.portal_library_signed_in = false
	campus.portal_library_error = null
	state.snapshot = null
	state.marks_snapshot = null
	state.marks_selected = 0
	state.attempted.fill(true)
	state.signed_in = false
	state.error = null
	state.selected = 0
	render_schedule()
}


internal fun MainActivity.journal_actions(): LinearLayout {
	val state = campus.attestation
	val signed_in = state.signed_in || state.repository.has_remembered_session()
	val primary = if (signed_in && !state.loading && !campus.portal_library_loading)
		listOf(page_action_icon(PageAction.REFRESH, tr(this, "Refresh", "Обновить", "Actualiser")) { load_attestation() }) else emptyList()
	val more = mutableListOf<Pair<String, () -> Unit>>()
	more.add(tr(this, "Source", "Источник", "Source") to {
		campus_open(Uri.parse(if (campus.journal_tab == 0) attestation_url else org.example.rsreuwidget.journal.marks_url))
	})
	if (signed_in && !state.loading && !campus.portal_library_loading && !campus.downloading)
		more.add(tr(this, "Sign out", "Выйти", "Déconnexion") to { university_sign_out() })
	return page_actions(primary, more)
}
