/*
 * Copyright (c) 2026 Retro Music contributors.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 */
package code.name.monkey.retromusic.appwidgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import code.name.monkey.appthemehelper.util.VersionUtils
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.appwidgets.base.BaseAppWidget
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.service.MusicService
import code.name.monkey.retromusic.service.MusicService.Companion.ACTION_PLAY_FROM_WIDGET
import code.name.monkey.retromusic.service.MusicService.Companion.ACTION_TOGGLE_PAUSE
import code.name.monkey.retromusic.service.MusicService.Companion.QUEUE_CHANGED

/**
 * 2x2 widget showing only covers, stacked. Swipe up or down to browse the queue and tap a cover
 * to play it, or to pause and resume the current one. Widgets are never told about swipes.
 */
class AppWidgetSquare : BaseAppWidget() {

    override fun defaultAppWidget(context: Context, appWidgetIds: IntArray) {
        pushUpdate(context, appWidgetIds, buildViews(context))
    }

    // A snapshot kept from before the last widget was removed would be out of date.
    override fun onEnabled(context: Context) {
        published = null
    }

    override fun notifyChange(service: MusicService, what: String) {
        if (what == QUEUE_CHANGED) performUpdate(service, null) else super.notifyChange(service, what)
    }

    override fun performUpdate(service: MusicService, appWidgetIds: IntArray?) {
        val state = service.playingQueue.toList() to service.position
        // Before the service has restored its queue, leave the widget on the saved one.
        val changed = state != published && (published != null || state.first.isNotEmpty())
        if (changed) published = state

        pushUpdate(service, appWidgetIds, buildViews(service))

        if (changed) {
            val manager = AppWidgetManager.getInstance(service)
            val ids = appWidgetIds
                ?: manager.getAppWidgetIds(ComponentName(service, javaClass))
            manager.notifyAppWidgetViewDataChanged(ids, R.id.stack)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.app_widget_square)
        views.setRemoteAdapter(R.id.stack, Intent(context, SquareWidgetService::class.java))
        // The stack always starts at the current song, so showing it means showing the first one.
        views.setDisplayedChild(R.id.stack, 0)
        views.setPendingIntentTemplate(R.id.stack, buildTemplateIntent(context))

        // Shown only while the queue is empty
        views.setEmptyView(R.id.stack, R.id.image)
        views.setImageViewBitmap(R.id.image, createCover(context, null))
        views.setOnClickPendingIntent(
            R.id.image,
            buildPendingIntent(
                context,
                ACTION_TOGGLE_PAUSE,
                ComponentName(context, MusicService::class.java)
            )
        )
        return views
    }

    /** Mutable, so that each cover can add which song it is. */
    private fun buildTemplateIntent(context: Context): PendingIntent {
        val intent = Intent(context, MusicService::class.java).setAction(ACTION_PLAY_FROM_WIDGET)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (VersionUtils.hasS()) flags = flags or PendingIntent.FLAG_MUTABLE
        return if (VersionUtils.hasOreo()) {
            PendingIntent.getForegroundService(context, 0, intent, flags)
        } else {
            PendingIntent.getService(context, 0, intent, flags)
        }
    }

    fun createCover(context: Context, cover: Bitmap?): Bitmap {
        val radius = IMAGE_SIZE * CORNER_FRACTION
        return createRoundedBitmap(
            getAlbumArtDrawable(context, cover),
            IMAGE_SIZE,
            IMAGE_SIZE,
            radius,
            radius,
            radius,
            radius
        )!!
    }

    companion object {

        const val NAME = "app_widget_square"

        const val IMAGE_SIZE = 360
        private const val CORNER_FRACTION = 0.15f

        /** Queue and position last sent by the service, null until it has sent one. */
        @Volatile
        var published: Pair<List<Song>, Int>? = null
            private set

        private var mInstance: AppWidgetSquare? = null

        val instance: AppWidgetSquare
            @Synchronized get() {
                if (mInstance == null) {
                    mInstance = AppWidgetSquare()
                }
                return mInstance!!
            }
    }
}
