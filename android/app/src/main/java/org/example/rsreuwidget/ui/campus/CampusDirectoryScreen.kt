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

internal fun MainActivity.render_campus_directory() {
	content.addView(text(tr(this, "Campus buildings", "Корпуса РГРТУ", "Bâtiments du campus"), 17f))
	content.addView(text(tr(this, "Ryazan, Gagarina St., 59/1", "Рязань, ул. Гагарина, 59/1", "Riazan, rue Gagarina, 59/1"), 14f))
	content.addView(command(tr(this, "Official building directory", "Официальный справочник корпусов", "Annuaire officiel des bâtiments")) {
		campus_open(Uri.parse("https://quality.rsreu.ru/vuz/ahr/khozyajstvennoe-upravlenie"))
	})
	content.addView(command(tr(this, "University structure", "Структура университета", "Structure de l’université")) {
		campus_open(Uri.parse("https://rsreu.ru/vuz/structure"))
	})
	content.addView(command(tr(this, "Open on map", "Открыть на карте", "Ouvrir sur la carte")) {
		campus_open(Uri.parse("https://www.openstreetmap.org/search?query=" + Uri.encode("Рязань, Гагарина 59/1")))
	})
	content.addView(text(tr(this, "Verified floor plans are not available yet.", "Проверенных поэтажных планов пока нет.", "Plans d’étage vérifiés non disponibles."), 12f, muted))
}
