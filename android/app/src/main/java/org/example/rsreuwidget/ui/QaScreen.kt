package org.example.rsreuwidget.ui

import android.view.View
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr



internal fun MainActivity.render_qa() {
	val entries = listOf(
		tr(this, "How can I customize the appearance?", "Как настроить внешний вид приложения?", "Comment personnaliser l’apparence de l’application ?") to tr(this,
			"Make Shhdule your own: in Settings → Interface, choose a theme, font, text size or app icon. Use the theme editor to create your own palette. The Pets and Menu sections settings let you choose which companions and optional sections are visible.",
			"Настройте Shhdule под себя: в разделе «Настройки → Интерфейс» можно изменить тему, шрифт, размер текста и значок приложения. В конструкторе тем можно создать собственную цветовую схему. В разделах «Питомцы» и «Разделы меню» можно выбрать, какие элементы будут отображаться.",
			"Personnalisez Shhdule dans Paramètres → Interface : thème, police, taille du texte et icône. Créez votre propre palette dans l’éditeur de thème. Les rubriques Compagnons et Rubriques du menu permettent de choisir les éléments affichés."),
		tr(this, "Why were my settings not saved?", "Почему изменения в настройках не сохранились?", "Pourquoi mes paramètres n’ont-ils pas été enregistrés ?") to tr(this,
			"After changing settings, scroll to the bottom of the screen and tap [ Save ] before leaving. Otherwise, changes that require saving may be lost.",
			"После изменения настроек прокрутите экран до конца и нажмите [ Сохранить ] перед выходом. Иначе изменения, требующие сохранения, могут быть потеряны.",
			"Après avoir modifié les paramètres, faites défiler l’écran jusqu’en bas et appuyez sur [ Enregistrer ] avant de quitter. Sinon, les modifications qui nécessitent un enregistrement risquent d’être perdues."),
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
			heading.text = "$question  ${if (expanded) "▴" else "▾"}"
		}
		heading.setPadding(dp(2), dp(2), dp(2), dp(2))
		heading.includeFontPadding = false
		content.addView(heading, LinearLayout.LayoutParams(-1, -2))
		content.addView(body, LinearLayout.LayoutParams(-1, -2))
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}
	content.addView(command(tr(this, "Diagnostics", "Диагностика", "Diagnostic")) { show_diagnostics() })
}
