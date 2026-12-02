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
		App: Shhdule $version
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



internal fun help_text(): String = listOf(
	"help" to "list commands",
	"voice" to "interact with your pet",
	"sleep" to "let your pet sleep",
	"panic" to "simulate a kernel panic",
	"fastfetch" to "show device info",
	"cmatrix" to "digital rain (q to stop)",
	"propaganda" to "GNU/Linux department",
	"color" to "[white|green|cyan|amber|pink]",
	"reset" to "restore default colors",
	"uname" to "kernel version",
	"whoami" to "virtual user",
	"pwd" to "virtual directory",
	"echo TEXT" to "print text",
	"ls" to "virtual files",
	"fortune" to "random message",
	"sudo" to "virtual root check",
	"schedule" to "today's classes",
	"tomorrow" to "tomorrow's classes",
	"next" to "next cached class",
	"tasks" to "pending tasks",
	"makeup" to "make-up classes",
	"free" to "open room search",
	"ping" to "check schedule server via HTTP",
	"theme" to "current theme",
	"cowsay TEXT" to "ASCII cow",
	"vim" to "escape Vim",
	"clear" to "clear screen",
	"exit" to "return to schedule"
).joinToString("\n", postfix = "\n") { (command, description) ->
	"${command.padEnd(12)}\t$description"
}



internal fun fortune_text(): String = listOf(
	"Read the source, Luke.",
	"The cat has occupied /dev/null.",
	"There is no place like /home.",
	"The best dependency is the one you do not need.",
	"Your attendance has been optimized out by the compiler.",
	"Segmentation fault (coffee dumped).",
	"The lecture was not declared in this scope.",
	"It works on my machine. Unfortunately, the exam is on yours.",
	"The scheduler found a free slot. The university disagrees.",
	"The kernel is stable. Your sleep schedule is not.",
	"There are 10 types of students: those who understand binary and those who need a retake.",
	"A wild deadline appeared. Running is not supported.",
	"Your homework is in a detached HEAD state.",
	"git blame: group project edition.",
	"The bug is reproducible only during the demonstration.",
	"The professor has rejected your pull request.",
	"You cannot malloc more motivation.",
	"Undefined behavior is not a study strategy.",
	"Your coffee buffer has underflowed.",
	"The exam is not an optional dependency.",
	"A reboot will not reset your attendance.",
	"The lab report compiles. The explanations do not.",
	"sudo pass-exam: permission denied.",
	"Today's lesson: never trust an uninitialized deadline.",
	"The printer has entered a permanent deadlock.",
	"Your brain is swapping. Please allocate more sleep.",
	"The shortest path to the classroom includes a locked door.",
	"The pet has higher scheduling priority than your homework.",
	"Free software. Expensive coffee.",
	"GNU/Linux Department: no mandatory reboot between lectures.",
	"The task was successfully postponed to an unspecified release.",
	"Your TODO list has achieved infinite recursion.",
	"The university API returned more questions than answers.",
	"One does not simply exit Vim five minutes before class.",
	"The homework passed all tests except the teacher's.",
	"The system has detected an unexpected Monday.",
	"Your semester is running without a backup.",
	"The schedule is eventually consistent. Allegedly.",
	"Your motivation is currently a zombie process.",
	"Try turning the lecture off and on again."
).random() + "\n"
