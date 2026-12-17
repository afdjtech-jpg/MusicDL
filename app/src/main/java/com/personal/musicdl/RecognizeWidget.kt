package com.personal.musicdl

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Widget de pantalla de inicio: dragón para reconocer + controles de la música. */
class RecognizeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetState.push(context)
    }
}

object WidgetState {
    var title: String? = null
    var artist: String? = null
    var playing = false

    fun update(context: Context, title: String?, artist: String?, playing: Boolean) {
        if (title == this.title && artist == this.artist && playing == this.playing) return
        this.title = title; this.artist = artist; this.playing = playing
        push(context)
    }

    fun push(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, RecognizeWidget::class.java))
        if (ids.isEmpty()) return
        val v = RemoteViews(context.packageName, R.layout.widget_recognize)
        v.setTextViewText(R.id.w_title, title?.takeIf { it.isNotBlank() } ?: "Toca el dragón para reconocer")
        v.setTextViewText(R.id.w_artist, artist?.takeIf { it.isNotBlank() } ?: "MusicDL")
        v.setImageViewResource(R.id.w_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)

        val rec = PendingIntent.getActivity(
            context, 100,
            Intent(context, RecognizeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        v.setOnClickPendingIntent(R.id.w_recognize, rec)
        val open = PendingIntent.getActivity(
            context, 101, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        v.setOnClickPendingIntent(R.id.w_title, open)
        v.setOnClickPendingIntent(R.id.w_artist, open)
        v.setOnClickPendingIntent(R.id.w_prev, action(context, WidgetActionReceiver.PREV, 102))
        v.setOnClickPendingIntent(R.id.w_play, action(context, WidgetActionReceiver.TOGGLE, 103))
        v.setOnClickPendingIntent(R.id.w_next, action(context, WidgetActionReceiver.NEXT, 104))
        mgr.updateAppWidget(ids, v)
    }

    private fun action(context: Context, a: String, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, WidgetActionReceiver::class.java).setAction(a),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

/** Recibe los botones del widget y los manda al reproductor. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        val app = context.applicationContext
        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                when (action) {
                    PREV -> c.seekToPrevious()
                    NEXT -> c.seekToNext()
                    TOGGLE -> if (c.isPlaying) c.pause() else if (c.mediaItemCount > 0) { c.prepare(); c.play() } else {
                        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                c.release()
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    companion object {
        const val PREV = "com.personal.musicdl.PREV"
        const val NEXT = "com.personal.musicdl.NEXT"
        const val TOGGLE = "com.personal.musicdl.TOGGLE"
    }
}
