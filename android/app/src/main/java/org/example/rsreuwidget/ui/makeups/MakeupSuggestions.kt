package org.example.rsreuwidget.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AutoCompleteTextView
import android.widget.BaseAdapter
import android.widget.Filter
import android.widget.Filterable
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.MakeupSubject
import org.example.rsreuwidget.schedule.cached_makeup_lessons
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.typography_scale
import java.util.Locale

internal data class MakeupSuggestions(val subjects: List<String>, val teachers: List<String>, val rooms: List<String>, val numbers: List<String>)



internal fun MainActivity.makeup_suggestions(subjects: List<MakeupSubject>): MakeupSuggestions {
	val lessons = cached_makeup_lessons(this)
	val slots = subjects.flatMap { it.slots }
	val subgroup = Regex("""\s*\(\d+(?:\s*,\s*\d+)*\)$""")
	val teachers = lessons.flatMap { lesson ->
		if (lesson.teacher_links.isNotEmpty()) lesson.teacher_links.map { it.label }
		else teacher_rows(lesson.teachers).map { it.replace(subgroup, "") }
	}
	val rooms = lessons.flatMap { lesson ->
		if (lesson.room_links.isNotEmpty()) lesson.room_links.map { it.label }
		else lesson.rooms.replace(Regex("""\s*\(\d+(?:\s*,\s*\d+)*\)"""), "")
			.split('/', ';', ',', '\n').map { it.trim() }
	}.filterNot { it.equals("REMOTE", ignoreCase = true) }
	val rsreu = settings(this).university == "rsreu"
	val known_teachers = if (rsreu) favorites(this).map { it.label } +
		browse_states[BrowseMode.TEACHER]?.catalog?.targets.orEmpty().map { it.label } else emptyList()
	val known_rooms = if (rsreu) browse_states[BrowseMode.ROOM]?.catalog?.targets.orEmpty().map { it.label } else emptyList()
	return MakeupSuggestions(
		subjects.map { it.title } + lessons.map { it.title },
		slots.map { it.teacher } + teachers + known_teachers,
		slots.map { it.room } + rooms + known_rooms,
		((1..8).toList() + slots.flatMap { listOfNotNull(it.number, it.denominator_number) }).distinct().map { it.toString() })
}



internal fun makeup_autocomplete_key(value: String): String = value.trim().lowercase(Locale.ROOT)
	.replace('ё', 'е').replace(Regex("\\s+"), " ")



internal fun filter_makeup_suggestions(values: List<String>, query: String): List<String> {
	val key = makeup_autocomplete_key(query)
	return values.asSequence().map { it.trim() }.filter { it.isNotBlank() }
		.distinctBy { makeup_autocomplete_key(it) }
		.filter { makeup_autocomplete_key(it).contains(key) }
		.sortedBy { if (makeup_autocomplete_key(it).startsWith(key)) 0 else 1 }
		.take(8).toList()
}



private class MakeupSuggestionAdapter(private val activity: MainActivity, private val candidates: List<String>) : BaseAdapter(), Filterable {
	private var visible = emptyList<String>()
	private val suggestions_filter = object : Filter() {
		override fun performFiltering(constraint: CharSequence?): FilterResults {
			val matches = filter_makeup_suggestions(candidates, constraint?.toString().orEmpty())
			return FilterResults().apply { values = matches; count = matches.size }
		}

		override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
			visible = (results?.values as? List<*>)?.filterIsInstance<String>().orEmpty()
			if (visible.isEmpty()) notifyDataSetInvalidated() else notifyDataSetChanged()
		}
	}

	override fun getCount(): Int = visible.size
	override fun getItem(position: Int): String = visible[position]
	override fun getItemId(position: Int): Long = position.toLong()
	override fun getFilter(): Filter = suggestions_filter

	override fun getView(position: Int, convertView: View?, parent: ViewGroup): View = activity.text(getItem(position), 14f).apply {
		gravity = Gravity.CENTER_VERTICAL
		minHeight = activity.dp(44)
		setPadding(activity.dp(10), activity.dp(6), activity.dp(10), activity.dp(6))
		setBackgroundColor(activity.palette.surface)
	}
}



internal fun MainActivity.makeup_input(value: String, candidates: List<String>): AutoCompleteTextView = AutoCompleteTextView(this).apply {
	setSingleLine(true)
	typeface = display_font
	textSize = 15f * typography_scale(this@makeup_input, display_font)
	gravity = Gravity.CENTER_VERTICAL
	setTextColor(palette.primary)
	setHintTextColor(muted)
	setHighlightColor(selection_background())
	terminal_input_style(palette.primary)
	threshold = 1
	setDropDownBackgroundDrawable(dropdown_window_background())
	set_makeup_candidates(this@makeup_input, candidates)
	setText(value, false)
}



internal fun AutoCompleteTextView.set_makeup_candidates(activity: MainActivity, candidates: List<String>) {
	val suggestions = MakeupSuggestionAdapter(activity, candidates.toList())
	dismissDropDown()
	setAdapter(suggestions)
	setOnClickListener {
		if (text.isNullOrBlank()) suggestions.getFilter().filter("") { count ->
			if (count > 0 && isAttachedToWindow && hasFocus() && text.isNullOrBlank()) showDropDown()
		}
	}
}
