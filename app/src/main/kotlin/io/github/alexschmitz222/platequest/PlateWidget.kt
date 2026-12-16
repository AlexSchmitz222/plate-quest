// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: rank, number of finds and what is missing for the next rank. Tapping it opens the app. */
class PlateWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private fun views(context: Context): RemoteViews {
            val lines = AtlasStore(context).widgetLines
            val open = PendingIntent.getActivity(context, 0, Intent(context, AppActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            return RemoteViews(context.packageName, R.layout.widget).apply {
                setTextViewText(R.id.widget_rank, lines.getOrNull(0)?.ifEmpty { null } ?: context.getString(R.string.app_name))
                setTextViewText(R.id.widget_found, lines.getOrNull(1).orEmpty())
                setTextViewText(R.id.widget_next, lines.getOrNull(2).orEmpty())
                setOnClickPendingIntent(R.id.widget_root, open)
            }
        }

        /** The widget and the launcher icon from the stored finds, in the app language (also used when a find comes in while the app is closed). */
        fun refresh(context: Context, atlas: io.github.alexschmitz222.platequest.core.Atlas, countries: List<io.github.alexschmitz222.platequest.core.Country>) {
            val store = AtlasStore(context)
            val localized = store.language?.let { tag ->
                val config = android.content.res.Configuration(context.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag(tag)) }
                context.createConfigurationContext(config)
            } ?: context
            Forms.feminine = store.feminine
            val found = countries.filter { it.partOf == null }.sumOf { atlas.progress(it).found }
            val rank = io.github.alexschmitz222.platequest.core.Ranks.of(found)
            val missing = io.github.alexschmitz222.platequest.core.Ranks.missing(found)
            val game = store.gamification
            store.widgetLines = if (game) listOf(
                localized.getString(rankRes(rank)), localized.resources.getQuantityString(R.plurals.widget_found, found, found),
                if (missing == null) localized.getString(R.string.widget_top) else localized.resources.getQuantityString(R.plurals.widget_missing, missing, missing),
            ) else listOf(localized.getString(R.string.app_name), localized.resources.getQuantityString(R.plurals.widget_found, found, found), "")
            update(context)
            LauncherIcon.apply(context, if (game && store.rankIcon) rank else null)
        }

        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlateWidget::class.java))
            if (ids.isNotEmpty()) ids.forEach { manager.updateAppWidget(it, views(context)) }
        }
    }
}
