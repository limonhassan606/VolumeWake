package com.volumewake.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.volumewake.app.R
import com.volumewake.app.container
import com.volumewake.app.core.TriggerAction

/** Home-screen widget with one big "Lock" button. */
class LockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_lock)
            val intent = Intent(context, ActionReceiver::class.java)
                .setAction(ActionReceiver.ACTION_RUN)
                .putExtra(ActionReceiver.EXTRA_ACTION, TriggerAction.SCREEN_OFF.name)
            val pending = PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}

/** Executes one [TriggerAction] on behalf of the widget. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RUN) return
        val action = intent.getStringExtra(EXTRA_ACTION)
            ?.let { name -> TriggerAction.values().firstOrNull { it.name == name } }
            ?: return
        val c = context.applicationContext.container
        c.actions.run(action, c.settings.value.haptic)
    }

    companion object {
        const val ACTION_RUN = "com.volumewake.app.action.RUN"
        const val EXTRA_ACTION = "action"
    }
}
