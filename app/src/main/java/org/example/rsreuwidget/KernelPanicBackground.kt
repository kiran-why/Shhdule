package org.example.rsreuwidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable

internal class KernelPanicBackground(context: Context) : Drawable() {
	private val density = context.resources.displayMetrics.density
	private val margin = 10f * density
	private val line_height = 14f * density
	private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		color = 0xFF262626.toInt()
		typeface = Typeface.MONOSPACE
		textSize = 10f * density
	}
	private var lines = emptyList<String>()
	private var background_alpha = 255

	// Decorative example only: never read or display the device's actual kernel log.
	private val panic_log = listOf(
		"[    0.000000] Linux version 6.12.0-shhware",
		"[    0.000000] Command line: quiet loglevel=3",
		"[    0.000000] x86/fpu: Supporting XSAVE feature",
		"[    0.000000] BIOS-provided physical RAM map:",
		"[    0.000000] NX (Execute Disable) protection: active",
		"[    0.000000] Zone ranges:",
		"[    0.000000]   DMA      [mem 0x00001000-0x00ffffff]",
		"[    0.000000]   Normal   [mem 0x01000000-...]",
		"[    0.012000] smpboot: CPU0: boot processor",
		"[    0.023000] printk: console [tty0] enabled",
		"[    0.041000] clocksource: tsc-early",
		"[    0.063000] devtmpfs: initialized",
		"[    0.085000] NET: Registered PF_UNIX protocol family",
		"[    0.104000] VFS: Disk quotas dquot_6.6.0",
		"[    0.152000] workingset: timestamp_bits=36",
		"[    0.217000] Run /init as init process",
		"[    0.217001]   with arguments:",
		"[    0.217002]     /init",
		"[    0.217003]   with environment:",
		"[    0.217004]     HOME=/",
		"[    0.217005]     TERM=linux",
		"[    0.318000] init[1]: segfault at 0",
		"[    0.318001] Kernel panic - not syncing:",
		"[    0.318002] Attempted to kill init! exitcode=0x0000000b",
		"[    0.318003] CPU: 0 PID: 1 Comm: init Not tainted",
		"[    0.318004] Call Trace:",
		"[    0.318005]  <TASK>",
		"[    0.318006]  dump_stack_lvl",
		"[    0.318007]  panic",
		"[    0.318008]  do_exit",
		"[    0.318009]  do_group_exit",
		"[    0.318010]  get_signal",
		"[    0.318011]  arch_do_signal_or_restart",
		"[    0.318012]  exit_to_user_mode_prepare",
		"[    0.318013]  irqentry_exit_to_user_mode",
		"[    0.318014]  exc_page_fault",
		"[    0.318015]  asm_exc_page_fault",
		"[    0.318016]  RIP: 0033:0000000000000000",
		"[    0.318017]  </TASK>",
		"[    0.318018] Kernel Offset: disabled",
		"[    0.318019] ---[ end Kernel panic - not syncing: ",
		"[    0.318020] Attempted to kill init! ]---"
	)



	override fun onBoundsChange(bounds: Rect) {
		super.onBoundsChange(bounds)
		val width = bounds.width() - 2 * margin
		val columns = (width / paint.measureText("M")).toInt().coerceAtLeast(1)
		lines = if (width > 0) panic_log.flatMap { it.chunked(columns) } else emptyList()
	}



	override fun draw(canvas: Canvas) {
		if (bounds.isEmpty) return
		val save = canvas.save()
		canvas.clipRect(bounds)
		canvas.drawColor(Color.argb(background_alpha, 0, 0, 0))
		val x = bounds.left + margin
		var y = bounds.top + margin - paint.ascent()

		for (line in lines) {
			if (y > bounds.bottom) break
			canvas.drawText(line, x, y, paint)
			y += line_height
		}

		canvas.restoreToCount(save)
	}



	override fun setAlpha(alpha: Int) {
		background_alpha = alpha.coerceIn(0, 255)
		paint.alpha = background_alpha
		invalidateSelf()
	}



	override fun setColorFilter(colorFilter: ColorFilter?) {
		paint.colorFilter = colorFilter
		invalidateSelf()
	}



	@Suppress("DEPRECATION")
	override fun getOpacity(): Int = if (background_alpha == 255) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT
}
