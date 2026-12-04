package org.example.rsreuwidget.ui

import android.view.View
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr



internal fun MainActivity.render_qa() {
	val entries = listOf(
		tr(this, "How do I find rooms free during a class?", "Как найти свободные аудитории на определённой паре?", "Comment trouver les salles libres pendant un cours ?") to tr(this,
			"Choose the day and building on the Rooms screen. Open Find free rooms and select By class or By time. Search checks rooms in batches. Unknown or unpublished schedules are not treated as free.",
			"Выберите день и корпус в разделе «Аудитории». Откройте «Найти свободные аудитории» и выберите поиск по паре или времени. Аудитории проверяются порциями. Неизвестное или неопубликованное расписание не считается свободным.",
			"Choisissez le jour et le bâtiment dans Salles. Ouvrez Trouver des salles libres et choisissez par cours ou par horaire. Les salles sont vérifiées par lots. Un emploi du temps inconnu ou non publié ne signifie pas que la salle est libre."),
		tr(this, "Can I hide widget pets?", "Можно ли скрыть питомцев на виджетах?", "Puis-je masquer les compagnons sur les widgets ?") to tr(this,
			"Widget pets are disabled by default. Enable Show pets on widgets (experimental) in Settings → Widgets. This does not change the pet inside the app. Widget animations are finite loops and depend on the launcher.",
			"По умолчанию питомцы на виджетах выключены. Их можно включить в разделе «Настройки → Виджеты → Показывать питомцев на виджетах (экспериментально)». Питомец внутри приложения не изменится. Анимация виджетов циклическая и зависит от лаунчера.",
			"Les compagnons sont désactivés par défaut sur les widgets. Activez Afficher les compagnons sur les widgets (expérimental) dans Paramètres → Widgets. Le compagnon dans l’application ne change pas. L’animation est cyclique et dépend du lanceur."),
		tr(this, "What does ENQUEUED mean in diagnostics?", "Что значит ENQUEUED в диагностике?", "Que signifie ENQUEUED dans le diagnostic ?") to tr(this,
			"It is not a bug by itself. ENQUEUED means Android has accepted the background task and will run it when the required conditions are met.",
			"Это не ошибка само по себе. ENQUEUED означает, что Android принял фоновую задачу и запустит её, когда будут выполнены нужные условия.",
			"Ce n’est pas un bug en soi. ENQUEUED signifie qu’Android a accepté la tâche et l’exécutera quand les conditions seront réunies."),
		tr(this, "How do updates work now?", "Как теперь работают обновления?", "Comment fonctionnent désormais les mises à jour ?") to tr(this,
			"The release manager loads data from GitHub each time you open it, shows the release title and tag, and lets you refresh the list manually without closing the window.",
			"Менеджер версий загружает данные с GitHub при каждом открытии, показывает название релиза и тег, а также позволяет вручную обновить список без закрытия окна.",
			"Le gestionnaire de versions charge GitHub à chaque ouverture, affiche le titre du release et le tag, et permet une actualisation manuelle sans fermer la fenêtre."),
		tr(this, "How can I customize the appearance?", "Как настроить внешний вид приложения?", "Comment personnaliser l’apparence de l’application ?") to tr(this,
			"Make Shhdule your own: in Settings → Interface, choose a theme, font, text size or app icon. Use the theme editor to create your own palette. The Pets and Navigation and menu settings let you choose which companions and optional sections are visible.",
			"Настройте Shhdule под себя: в разделе «Настройки → Интерфейс» можно изменить тему, шрифт, размер текста и значок приложения. В конструкторе тем можно создать собственную цветовую схему. В разделах «Питомцы» и «Навигация и меню» можно выбрать, какие элементы будут отображаться.",
			"Personnalisez Shhdule dans Paramètres → Interface : thème, police, taille du texte et icône. Créez votre propre palette dans l’éditeur de thème. Les rubriques Compagnons et Navigation et menu permettent de choisir les éléments affichés."),
		tr(this, "How are settings saved?", "Как сохраняются настройки?", "Comment enregistrer les paramètres ?") to tr(this,
			"Settings are saved automatically. Enter a valid faculty and group to apply schedule changes.",
			"Настройки сохраняются автоматически. Для изменения расписания введите корректные факультет и группу.",
			"Les paramètres sont enregistrés automatiquement. Saisissez une faculté et un groupe valides pour modifier l’emploi du temps."),
		tr(this, "Connection error", "Ошибка подключения", "Erreur de connexion") to tr(this,
			"Check that the internet and the official source website work. Refresh the schedule. Try disabling VPN temporarily, or use your VPN client's per-app exclusion (for example Happ, if available) and exclude Shhdule. Reconnect the VPN and try again. The university server may also be temporarily unavailable.",
			"Проверьте интернет и доступность официального сайта. Обновите расписание. Попробуйте временно выключить VPN или, если ваш VPN-клиент поддерживает исключения приложений (например Happ), добавьте Shhdule в список обхода VPN. Переподключите VPN и повторите загрузку. Возможно, сервер университета временно недоступен.",
			"Vérifiez Internet et le site officiel. Actualisez l’emploi du temps. Désactivez temporairement le VPN ou excluez Shhdule du VPN si votre client le permet (par exemple Happ). Reconnectez le VPN et réessayez. Le serveur universitaire peut être indisponible."),
		tr(this, "Schedule is missing", "Расписание не загрузилось", "Emploi du temps absent") to tr(this,
			"Check the university, faculty and group in Settings. Open Source to check whether the week is published, then Refresh. Previously cached weeks should remain accessible offline. Do not clear the cache as the first troubleshooting step.",
			"Проверьте университет, факультет и группу в настройках. Через «Источник» убедитесь, что неделя опубликована, затем нажмите «Обновить». Ранее загруженные недели должны быть доступны без интернета. Не очищайте кеш в первую очередь.",
			"Vérifiez l’université, la faculté et le groupe. Ouvrez la source pour vérifier la publication de la semaine, puis actualisez. Les semaines en cache devraient rester disponibles hors ligne. Ne videz pas le cache en premier."),
		tr(this, "Journal login fails", "Не удаётся войти в журнал", "Connexion au journal impossible") to tr(this,
			"Check your login and password on the official education portal. If the site works but the app does not, try signing in again. Do not share your password or session cookies in a bug report.",
			"Проверьте логин и пароль на официальном образовательном портале. Если сайт работает, а приложение нет, попробуйте войти повторно. Не отправляйте пароль и cookies сессии в отчёте об ошибке.",
			"Vérifiez vos identifiants sur le portail officiel. Si le site fonctionne, réessayez dans l’application. Ne partagez ni mot de passe ni cookies de session dans un rapport."),
		tr(this, "Widget is not updating", "Виджет не обновляется", "Le widget ne s’actualise pas") to tr(this,
			"Open Shhdule and refresh the schedule. Check Android battery and background restrictions for the app. If the issue persists, remove and add the widget again.",
			"Откройте Shhdule и обновите расписание. Проверьте ограничения фоновой работы и батареи для приложения в Android. Если проблема сохраняется, удалите и добавьте виджет заново.",
			"Ouvrez Shhdule et actualisez l’emploi du temps. Vérifiez les restrictions de batterie et d’arrière-plan d’Android. Si nécessaire, retirez puis ajoutez le widget.")
	)
	for ((question, answer) in entries) {
		val body = text(answer, 14f, muted).apply {
			visibility = View.GONE
			setPadding(dp(2), 0, dp(2), dp(4))
		}
		lateinit var heading: android.widget.TextView
		heading = browse_field("$question  ▾") {
			val expanded = body.visibility != View.VISIBLE
			body.visibility = if (expanded) View.VISIBLE else View.GONE
			heading.text = action_label("$question  ${if (expanded) "▴" else "▾"}")
		}
		heading.setPadding(dp(2), dp(2), dp(2), dp(2))
		heading.includeFontPadding = false
		content.addView(heading, LinearLayout.LayoutParams(-1, -2))
		content.addView(body, LinearLayout.LayoutParams(-1, -2))
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}
	content.addView(command(tr(this, "Diagnostics", "Диагностика", "Diagnostic")) { show_diagnostics() })
}
