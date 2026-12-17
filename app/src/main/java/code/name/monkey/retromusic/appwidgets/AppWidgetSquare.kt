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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.appwidgets.base.BaseAppWidget
import code.name.monkey.retromusic.extensions.getTintedDrawable
import code.name.monkey.retromusic.glide.BlurTransformation
import code.name.monkey.retromusic.glide.RetroGlideExtension
import code.name.monkey.retromusic.glide.RetroGlideExtension.songCoverOptions
import code.name.monkey.retromusic.service.MusicService
import code.name.monkey.retromusic.service.MusicService.Companion.ACTION_REWIND
import code.name.monkey.retromusic.service.MusicService.Companion.ACTION_SKIP
import code.name.monkey.retromusic.service.MusicService.Companion.ACTION_TOGGLE_PAUSE
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition

/**
 * 2x2 widget: blurred cover, title, artist and a play button.
 * Launchers keep horizontal swipes for paging, so the left and right edges are tapped to skip.
 */
class AppWidgetSquare : BaseAppWidget() {
    private var target: Target<Bitmap>? = null // for cancellation

    override fun defaultAppWidget(context: Context, appWidgetIds: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.app_widget_square)
        views.setViewVisibility(R.id.media_titles, View.INVISIBLE)
        views.setImageViewBitmap(R.id.image, createBackground(context, null))
        setPlayPauseIcon(context, views, false)
        linkButtons(context, views)
        pushUpdate(context, appWidgetIds, views)
    }

    override fun performUpdate(service: MusicService, appWidgetIds: IntArray?) {
        val views = RemoteViews(service.packageName, R.layout.app_widget_square)
        val song = service.currentSong

        views.setViewVisibility(
            R.id.media_titles,
            if (song.title.isEmpty() && song.artistName.isEmpty()) View.INVISIBLE else View.VISIBLE
        )
        views.setTextViewText(R.id.title, song.title)
        views.setTextViewText(R.id.text, song.artistName)
        setPlayPauseIcon(service, views, service.isPlaying)
        linkButtons(service, views)

        service.runOnUiThread {
            if (target != null) {
                Glide.with(service).clear(target)
            }
            target = Glide.with(service)
                .asBitmap()
                .songCoverOptions(song)
                .load(RetroGlideExtension.getSongModel(song))
                .transform(
                    CenterCrop(),
                    BlurTransformation.Builder(service).blurRadius(BLUR_RADIUS).sampling(1).build()
                )
                .into(object : CustomTarget<Bitmap>(IMAGE_SIZE, IMAGE_SIZE) {
                    override fun onResourceReady(
                        resource: Bitmap,
                        transition: Transition<in Bitmap>?,
                    ) {
                        update(resource)
                    }

                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        update(null)
                    }

                    override fun onLoadCleared(placeholder: Drawable?) {}

                    private fun update(cover: Bitmap?) {
                        views.setImageViewBitmap(R.id.image, createBackground(service, cover))
                        pushUpdate(service, appWidgetIds, views)
                    }
                })
        }
    }

    /** Rounded and darkened copy of the cover, so the white text stays readable on any art. */
    private fun createBackground(context: Context, cover: Bitmap?): Bitmap {
        val radius = IMAGE_SIZE * CORNER_FRACTION
        val bitmap = createRoundedBitmap(
            getAlbumArtDrawable(context, cover),
            IMAGE_SIZE,
            IMAGE_SIZE,
            radius,
            radius,
            radius,
            radius
        )!!
        Canvas(bitmap).drawColor(SCRIM_COLOR, PorterDuff.Mode.SRC_ATOP)
        return bitmap
    }

    private fun setPlayPauseIcon(context: Context, views: RemoteViews, isPlaying: Boolean) {
        val icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow
        views.setImageViewBitmap(
            R.id.button_play_pause_icon,
            context.getTintedDrawable(icon, Color.WHITE).toBitmap()
        )
    }

    private fun linkButtons(context: Context, views: RemoteViews) {
        val serviceName = ComponentName(context, MusicService::class.java)
        views.setOnClickPendingIntent(
            R.id.button_prev,
            buildPendingIntent(context, ACTION_REWIND, serviceName)
        )
        views.setOnClickPendingIntent(
            R.id.button_toggle_play_pause,
            buildPendingIntent(context, ACTION_TOGGLE_PAUSE, serviceName)
        )
        views.setOnClickPendingIntent(
            R.id.button_next,
            buildPendingIntent(context, ACTION_SKIP, serviceName)
        )
    }

    companion object {

        const val NAME = "app_widget_square"

        private const val IMAGE_SIZE = 240
        private const val BLUR_RADIUS = 8f
        private const val CORNER_FRACTION = 0.15f
        private const val SCRIM_COLOR = 0x80000000.toInt()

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
