package org.example.rsreuwidget.campus

import android.content.Context
import java.util.concurrent.Executors
import org.example.rsreuwidget.contacts.Contact
import org.example.rsreuwidget.contacts.ContactCategory
import org.example.rsreuwidget.contacts.read_contacts
import org.example.rsreuwidget.library.Material
import org.example.rsreuwidget.library.MaterialSubject
import org.example.rsreuwidget.library.read_materials

internal enum class CampusPage { CONTACTS, LIBRARY, ATTESTATION, QA, MAP }

internal fun campus_page_enabled(context: Context, page: CampusPage): Boolean =
	org.example.rsreuwidget.settings.preferences(context).getBoolean("menu_${page.name.lowercase(java.util.Locale.ROOT)}", page == CampusPage.QA)



internal fun menu_section_enabled(context: Context, section: String): Boolean =
	org.example.rsreuwidget.settings.preferences(context).getBoolean("menu_$section", true)



internal class CatalogState<T>(var entries: List<T>) {
	var loading = false
	var failed = false
	var error = ""
	var retained = false
	var attempted = false
	var query = ""
	var filter = 0
}

internal class CampusState(context: Context) {
	val contacts = CatalogState(read_contacts(context))
	val library = CatalogState(read_materials(context))
	var portal_materials: List<Material> = emptyList()
	var portal_library_loading = false
	var portal_library_attempted = false
	var portal_library_signed_in = false
	var portal_library_error: String? = null
	val expanded_contact_categories = mutableSetOf(ContactCategory.PERSONAL)
	val expanded_library_subjects = mutableSetOf<MaterialSubject>()
	val expanded_library_calculations = mutableSetOf<MaterialSubject>()
	val executor = Executors.newSingleThreadExecutor()
	var page: CampusPage? = null
	var journal_tab = 0
	val attestation = org.example.rsreuwidget.journal.AttestationState(context)
	var downloading = false
	var library_filters_open = false
	var library_author: String? = null
	var library_subject: MaterialSubject? = null
	var library_kind: org.example.rsreuwidget.library.MaterialKind? = null
	var pending_source: String? = null
	var pending_download: String? = null
}
