package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Dedicated 4×1 compact player bar widget provider so users on any Android 7–16 launcher
 * can pick a slim bar directly from the widget picker. Shares rendering, caching, and
 * cold-start transport logic with [VelvetPlaybackWidgetProvider].
 */
class VelvetCompactWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        VelvetPlaybackWidgetProvider.onProviderEnabled()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        VelvetPlaybackWidgetProvider.onAnyProviderDisabled(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        VelvetPlaybackWidgetProvider.invalidateWidgetPresenceCache()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        VelvetPlaybackWidgetProvider.updateWidgetIds(
            provider = this,
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            preferCompact = true
        )
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        VelvetPlaybackWidgetProvider.updateSingleWidgetOptions(
            provider = this,
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetId = appWidgetId,
            newOptions = newOptions,
            preferCompact = true
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        VelvetPlaybackWidgetProvider.handleActionIfSupported(this, context, intent)
    }
}
