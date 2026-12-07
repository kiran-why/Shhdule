package org.example.rsreuwidget.pets

internal data class SpriteFrameBounds(val left: Int, val right: Int)

/** Divides a horizontal strip without losing pixels when its width is not divisible by frame count. */
internal fun sprite_frame_bounds(total_width: Int, frame_count: Int, frame_index: Int): SpriteFrameBounds {
	require(total_width > 0 && frame_count > 0 && frame_index in 0 until frame_count)
	return SpriteFrameBounds(
		frame_index * total_width / frame_count,
		(frame_index + 1) * total_width / frame_count
	)
}


internal const val tux_summon_frames = 14
internal const val tux_flag_cell_width = 120
internal const val tux_flag_cell_height = 104
internal const val tux_flag_ground = 88
internal const val tux_flag_idle_left = 18
internal const val tux_flag_idle_right = 76
internal const val tux_flag_idle_top = 12

internal fun tux_flag_top(ground: Float, scale: Float): Float = ground - tux_flag_ground * scale
