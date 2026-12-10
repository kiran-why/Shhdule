package org.example.rsreuwidget.widgets

// A shared slot can contain different classes. Do not assign one class's color to the others.
internal fun widget_slot_type(types: List<String>): String = types.distinct().singleOrNull().orEmpty()
