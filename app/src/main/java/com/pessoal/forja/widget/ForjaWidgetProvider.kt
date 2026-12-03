package com.pessoal.forja.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.pessoal.forja.MainActivity
import com.pessoal.forja.R
import com.pessoal.forja.data.GymRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ForjaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val next = runCatching {
                val data = GymRepository(context).loadDashboard()
                data.days.firstOrNull { it.dayIndex !in data.completedDays }
            }.getOrNull()
            appWidgetIds.forEach { id ->
                val intent = Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_START_WORKOUT, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    id,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val views = RemoteViews(context.packageName, R.layout.widget_forja)
                views.setTextViewText(
                    R.id.widget_title,
                    if (next != null) "PRÓXIMO TREINO" else "CICLO CONCLUÍDO"
                )
                views.setTextViewText(
                    R.id.widget_subtitle,
                    if (next != null) {
                        "Treino ${next.letter} • ${next.title}"
                    } else {
                        "Novo ciclo em breve"
                    }
                )
                views.setOnClickPendingIntent(R.id.widget_start_button, pendingIntent)
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                appWidgetManager.updateAppWidget(id, views)
            }
            pendingResult.finish()
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                android.content.ComponentName(context, ForjaWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val intent = Intent(context, ForjaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
