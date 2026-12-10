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
	section_gap(24)
	content.addView(text(tr(this, "Campus map", "Карта РГРТУ", "Plan du campus"), 20f).apply { gravity = android.view.Gravity.CENTER })
	section_gap(12)
	content.addView(text(tr(this, "Development temporarily paused", "Работа над картой временно приостановлена", "Développement temporairement suspendu"), 16f).apply { gravity = android.view.Gravity.CENTER })
	section_gap(8)
	content.addView(text(tr(this, "This section will return when verified campus plans are available.", "Вернёмся к этому разделу, когда будут доступны проверенные планы университета.", "Cette rubrique reviendra lorsque les plans vérifiés seront disponibles."), 14f, muted).apply { gravity = android.view.Gravity.CENTER })
}
