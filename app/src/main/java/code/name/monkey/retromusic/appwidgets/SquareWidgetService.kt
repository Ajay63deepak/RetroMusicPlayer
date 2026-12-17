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

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.preference.PreferenceManager
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.glide.RetroGlideExtension
import code.name.monkey.retromusic.glide.RetroGlideExtension.songCoverOptions
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.providers.MusicPlaybackQueueStore
import code.name.monkey.retromusic.service.MusicService.Companion.EXTRA_WIDGET_POSITION
import code.name.monkey.retromusic.service.MusicService.Companion.EXTRA_WIDGET_SONG_ID
import code.name.monkey.retromusic.service.MusicService.Companion.SAVED_POSITION
import com.bumptech.glide.Glide
import java.util.concurrent.ExecutionException

/** Supplies the covers of [AppWidgetSquare]. */
class SquareWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CoverFactory(applicationContext)
}

private class CoverFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private var queue: List<Song> = emptyList()
    private var start = 0

    override fun onCreate() {}

    // Runs on a binder thread, so reading the saved queue and loading art may block.
    override fun onDataSetChanged() {
        val (songs, position) = AppWidgetSquare.published ?: Pair(
            MusicPlaybackQueueStore.getInstance(context).savedPlayingQueue,
            PreferenceManager.getDefaultSharedPreferences(context).getInt(SAVED_POSITION, 0)
        )
        queue = songs
        start = position.coerceIn(0, (songs.size - 1).coerceAtLeast(0))
    }

    override fun getCount() = queue.size

    override fun getViewAt(index: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.app_widget_square_item)
        if (index !in queue.indices) return views
        val position = (start + index) % queue.size
        val song = queue[position]

        val target = Glide.with(context)
            .asBitmap()
            .songCoverOptions(song)
            .load(RetroGlideExtension.getSongModel(song))
            .centerCrop()
            .submit(AppWidgetSquare.IMAGE_SIZE, AppWidgetSquare.IMAGE_SIZE)
        val cover = try {
            target.get()
        } catch (e: ExecutionException) {
            null // no artwork: the default cover is drawn instead
        }

        views.setImageViewBitmap(R.id.image, AppWidgetSquare.instance.createCover(context, cover))
        Glide.with(context).clear(target)
        views.setContentDescription(R.id.image, "${song.title}, ${song.artistName}")
        views.setOnClickFillInIntent(
            R.id.image,
            Intent()
                .putExtra(EXTRA_WIDGET_POSITION, position)
                .putExtra(EXTRA_WIDGET_SONG_ID, song.id)
        )
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount() = 1

    override fun getItemId(index: Int) = index.toLong()

    override fun hasStableIds() = false

    override fun onDestroy() {}
}
