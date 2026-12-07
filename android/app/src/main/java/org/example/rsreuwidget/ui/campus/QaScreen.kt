package org.example.rsreuwidget.ui

import android.view.View
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr



internal fun MainActivity.render_qa() {
	val entries = listOf(
		tr(this, "How do I connect OpenRouter or DeepSeek?", "Как подключить OpenRouter или DeepSeek?", "Comment connecter OpenRouter ou DeepSeek ?") to tr(this,
			"Open API settings in Assistant. For OpenRouter, create a key at https://openrouter.ai/keys, choose OpenRouter and paste the key. The free model router is selected by default. For DeepSeek, create a key at https://platform.deepseek.com/api_keys, choose DeepSeek and paste the key; deepseek-flash is selected by default for lower-cost everyday chat. For more demanding reasoning, you can enter deepseek-v4-pro in the Model field. Press Check and save. DeepSeek API is billed separately by usage, so check its current prices and balance. Never share your API key.\n\nOn the current network used for testing Shhdule, AI API requests have worked only with VPN enabled. This is not a general OpenRouter or DeepSeek requirement; it depends on the network and route. The same VPN may make edu.rsreu.ru or the Radik Telegram source unavailable. Shhdule does not yet route AI and university requests separately; this will be addressed later. If university data stops loading, temporarily disable VPN or use split tunneling if your VPN app supports it.",
			"Открой настройки API в разделе «Ассистент». Для OpenRouter создай ключ на https://openrouter.ai/keys, выбери OpenRouter и вставь ключ. Бесплатный маршрутизатор моделей выбран по умолчанию. Для DeepSeek создай ключ на https://platform.deepseek.com/api_keys, выбери DeepSeek и вставь ключ; по умолчанию используется экономичный deepseek-flash. Для более сложных задач можно указать deepseek-v4-pro в поле «Модель». Нажми «Проверить и сохранить». API DeepSeek оплачивается отдельно по использованию — проверь актуальные цены и баланс. Никому не передавай API-ключ.\n\nВ текущей сети, на которой проверяется Shhdule, запросы к AI API пока работают только при включённом VPN. Это не общее требование OpenRouter или DeepSeek: всё зависит от сети и маршрута. Тот же VPN может сделать недоступными edu.rsreu.ru или Telegram-источник Радика. Shhdule пока не умеет направлять AI-запросы и запросы к университету разными маршрутами; это решим позже. Если перестали загружаться университетские данные, временно отключи VPN или используй раздельную маршрутизацию, если её поддерживает VPN-клиент.",
			"Ouvrez les paramètres API dans Assistant. Pour OpenRouter, créez une clé sur https://openrouter.ai/keys, choisissez OpenRouter et collez la clé. Le routeur gratuit est sélectionné par défaut. Pour DeepSeek, créez une clé sur https://platform.deepseek.com/api_keys, choisissez DeepSeek et collez la clé ; deepseek-flash est sélectionné par défaut pour les échanges courants à moindre coût. Pour un raisonnement plus complexe, vous pouvez saisir deepseek-v4-pro dans le champ Modèle. Appuyez sur Vérifier et enregistrer. L’API DeepSeek est facturée séparément selon l’utilisation : vérifiez les tarifs et le solde actuels. Ne partagez jamais votre clé API.\n\nSur le réseau utilisé actuellement pour tester Shhdule, les requêtes AI ont fonctionné uniquement avec le VPN activé. Ce n’est pas une exigence générale d’OpenRouter ou DeepSeek : cela dépend du réseau et du routage. Le même VPN peut rendre edu.rsreu.ru ou la source Telegram Radik inaccessible. Shhdule ne sépare pas encore le routage des requêtes AI et universitaires ; cela sera traité plus tard. Si les données universitaires ne chargent plus, désactivez temporairement le VPN ou utilisez le split tunneling si votre client le permet."),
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
			"Check that the internet and the official source website work. Refresh the schedule. If the university portal is blocked by the VPN, temporarily disconnect it. Note that AI API requests may then stop working too, because Shhdule currently uses the same network route for both. If your VPN supports domain-based split tunneling, route the AI provider through VPN and university domains outside it. The university server may also be temporarily unavailable.",
			"Проверь интернет и доступность официального сайта. Обнови расписание. Если VPN мешает открыть портал университета, временно отключи его. Учти: AI API-запросы тоже могут перестать работать, потому что сейчас Shhdule использует один сетевой маршрут для обоих типов запросов. Если VPN поддерживает раздельную маршрутизацию по доменам, направь домены AI-провайдера через VPN, а университетские домены — напрямую. Возможно, сервер университета временно недоступен.",
			"Vérifiez Internet et le site officiel. Actualisez l’emploi du temps. Si le VPN bloque le portail universitaire, désactivez-le temporairement. Les requêtes API AI peuvent alors échouer aussi, car Shhdule utilise actuellement le même itinéraire réseau pour les deux. Si votre VPN prend en charge le split tunneling par domaine, faites passer le fournisseur AI par le VPN et les domaines universitaires directement. Le serveur universitaire peut également être indisponible."),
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
			if (Linkify.addLinks(this, Linkify.WEB_URLS)) {
				movementMethod = LinkMovementMethod.getInstance()
				setLinkTextColor(palette.accent)
			}
		}
		lateinit var heading: android.widget.TextView
		heading = browse_field("$question  ${collapse_marker(this, false)}") {
			val expanded = body.visibility != View.VISIBLE
			body.visibility = if (expanded) View.VISIBLE else View.GONE
			heading.text = action_label("$question  ${collapse_marker(this, expanded)}")
		}
		heading.setPadding(dp(2), dp(2), dp(2), dp(2))
		heading.includeFontPadding = false
		content.addView(heading, LinearLayout.LayoutParams(-1, -2))
		content.addView(body, LinearLayout.LayoutParams(-1, -2))
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}
	content.addView(command(tr(this, "Diagnostics", "Диагностика", "Diagnostic")) { show_diagnostics() })
}
