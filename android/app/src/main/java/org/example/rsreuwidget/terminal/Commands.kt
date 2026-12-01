package org.example.rsreuwidget.terminal

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import java.util.Locale
import org.example.rsreuwidget.settings.tr

@Suppress("DEPRECATION")
private fun device_info(context: Context): String {
	val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
	return """
		shh@android
		-----------
		OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
		Host: ${Build.MANUFACTURER} ${Build.MODEL}
		Kernel: ${System.getProperty("os.version") ?: "unknown"}
		ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}
		App: shh-schedule $version
		Theme: Shhware
		Shell: virtual
	""".trimIndent() + "\n"
}



internal fun fastfetch(context: Context): String {
	val memory = ActivityManager.MemoryInfo()
	val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
	val memory_text = if (manager != null) {
		manager.getMemoryInfo(memory)
		val gib = 1024.0 * 1024 * 1024
		String.format(Locale.ROOT, "%.1f / %.1f GiB", (memory.totalMem - memory.availMem) / gib, memory.totalMem / gib)
	} else "unknown"
	val minutes = SystemClock.elapsedRealtime() / 60_000
	return device_info(context).trimEnd() +
		"\nCPU: ${Runtime.getRuntime().availableProcessors()} available processors" +
		"\nMemory: $memory_text\nUptime: ${minutes / 60}h ${minutes % 60}m\n\n"
}



internal fun propaganda(context: Context): String = tr(context, """
	GNU/Linux Department
	====================
	Unofficial student department.

	Read the man pages.
	Compile your dreams.
	Free your software.
	Keep your system simple.

	Windows updates? We have lectures.
	macOS? Nice terminal. Almost.

	Students of all distros, unite!
	GNU/Linux Department is accepting recruits.
""".trimIndent(), """
	КАФЕДРА GNU/Linux
	====================
	Неофициальная студенческая кафедра.

	Читай man. Изучай исходники.
	Компилируй мечты.
	Свободному софту — свободные люди.

	Windows обновляется — пара идёт.
	macOS: хороший терминал. Почти.

	Линуксоиды всех дистрибутивов, объединяйтесь!
	Кафедра GNU/Linux принимает новобранцев.
""".trimIndent()) + "\n"
