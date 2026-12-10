package org.example.rsreuwidget.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import java.io.File
import java.util.UUID
import org.example.rsreuwidget.R
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.contacts.Contact
import org.example.rsreuwidget.contacts.ContactCategory
import org.example.rsreuwidget.contacts.contact_category
import org.example.rsreuwidget.contacts.contacts_url
import org.example.rsreuwidget.contacts.dial_number
import org.example.rsreuwidget.contacts.refresh_contacts
import org.example.rsreuwidget.contacts.read_personal_contacts
import org.example.rsreuwidget.contacts.save_personal_contacts
import org.example.rsreuwidget.contacts.personal_dial_number
import org.example.rsreuwidget.library.Material
import org.example.rsreuwidget.library.MaterialSubject
import org.example.rsreuwidget.library.MaterialKind
import org.example.rsreuwidget.library.material_category
import org.example.rsreuwidget.library.material_subject
import org.example.rsreuwidget.library.material_kind
import org.example.rsreuwidget.library.material_authors
import org.example.rsreuwidget.library.material_is_notes
import org.example.rsreuwidget.library.material_display_title
import org.example.rsreuwidget.library.material_source_url
import org.example.rsreuwidget.library.ordered_materials
import org.example.rsreuwidget.library.material_download_url
import org.example.rsreuwidget.library.download_material
import org.example.rsreuwidget.library.refresh_materials
import org.example.rsreuwidget.library.read_saved_materials
import org.example.rsreuwidget.library.remember_saved_material
import org.example.rsreuwidget.library.forget_saved_material
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.campus_label(page: CampusPage): String = when (page) {
	CampusPage.CONTACTS -> tr(this, "Contacts", "Контакты", "Contacts")
	CampusPage.LIBRARY -> tr(this, "Library", "Библиотека", "Bibliothèque")
	CampusPage.ATTESTATION -> tr(this, "Journal", "Журнал", "Journal")
	CampusPage.QA -> "Q/A"
	CampusPage.MAP -> tr(this, "Campus map", "Карта университета", "Plan du campus")
}



internal fun MainActivity.open_campus(page: CampusPage) {
	if (!org.example.rsreuwidget.campus.campus_page_enabled(this, page)) return
	settings_open = false
	makeups_open = false
	tasks_open = false
	browse_mode = null
	campus.page = page
	render_schedule()
	scroll.post { if (campus.page == page && !settings_open) scroll.scrollTo(0, 0) }
}



internal fun MainActivity.render_campus(page: CampusPage) {
	when (page) {
		CampusPage.CONTACTS -> render_contacts()
		CampusPage.LIBRARY -> render_library()
		CampusPage.ATTESTATION -> render_journal()
		CampusPage.QA -> render_qa()
		CampusPage.MAP -> render_campus_directory()
	}
}



internal fun MainActivity.campus_message(message: String) {
	Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}



internal fun MainActivity.campus_open(uri: Uri, action: String = Intent.ACTION_VIEW) {
	try {
		startActivity(Intent(action, uri).apply {
			if (uri.scheme == "content") {
				setDataAndType(uri, "application/pdf")
				addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
			}
		})
	} catch (_: android.content.ActivityNotFoundException) {
		campus_message(tr(this, "No compatible app", "Нет подходящего приложения", "Aucune application compatible"))
	}
}



internal fun MainActivity.campus_search(value: String, debounce: Boolean = false, on_input: (String) -> Unit = {}, actions: View? = null, on_change: (String) -> Unit) {
	val input = settings_input(value).apply {
		hint = tr(this@campus_search, "Search…", "Поиск…", "Rechercher…")
		setHintTextColor(muted)
		addTextChangedListener(object : TextWatcher {
			override fun beforeTextChanged(value: CharSequence?, start: Int, count: Int, after: Int) = Unit
			private var pending: Runnable? = null
			override fun onTextChanged(value: CharSequence?, start: Int, before: Int, count: Int) {
				val query = value?.toString().orEmpty()
				on_input(query)
				pending?.let { removeCallbacks(it) }
				if (!debounce) on_change(query) else {
					val update = Runnable { if (isAttachedToWindow) on_change(query) }
					pending = update
					postDelayed(update, 220L)
				}
			}
			override fun afterTextChanged(value: Editable?) = Unit
		})
	}
	if (actions == null) content.addView(input, LinearLayout.LayoutParams(-1, dp(44)))
	else {
		val search_row = row()
		search_row.addView(input, LinearLayout.LayoutParams(0, dp(44), 1f))
		search_row.addView(actions, LinearLayout.LayoutParams(-2, -2))
		content.addView(search_row)
	}
	section_gap(8)
}



internal fun MainActivity.campus_rule(parent: LinearLayout, section: Boolean = false) {
	parent.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		if (!section) setMargins(0, dp(6), 0, dp(6))
	})
}



internal fun MainActivity.campus_error(status: String, retained: Boolean) {
	content.addView(text(org.example.rsreuwidget.settings.data_load_message(this, status, retained), 12f, muted))
}



