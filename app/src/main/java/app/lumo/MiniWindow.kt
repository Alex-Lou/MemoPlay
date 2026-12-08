package app.lumo

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.core.content.ContextCompat
import app.lumo.player.Playback

/**
 * The mini window (picture in picture) of a video: its shape follows the
 * video, it grows out of the picture without a jump, and it has
 * −10 s / ⏯ / +10 s. [auto]: it opens by itself when the user leaves
 * (Android 12+; before, [MainActivity] asks for it).
 */
class MiniWindow(private val activity: Activity) {
    private var playing = false
    private var auto = false
    /** Where the picture is on screen: the window grows from there. */
    var bounds: Rect? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val p = Playback.player
            when (intent.getStringExtra(WHAT)) {
                BACK -> p.seekBack()
                TOGGLE -> if (p.isPlaying) p.pause() else Playback.resume()
                FORWARD -> p.seekForward()
            }
        }
    }

    fun start() {
        ContextCompat.registerReceiver(activity, receiver, IntentFilter(ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun stop() {
        runCatching { activity.unregisterReceiver(receiver) }
    }

    /** What the player shows: a video playing (or paused), and whether to open by itself on leaving. */
    fun update(playing: Boolean, auto: Boolean) {
        this.playing = playing
        this.auto = auto
        runCatching { activity.setPictureInPictureParams(params()) }
    }

    fun enter() {
        runCatching { activity.enterPictureInPictureMode(params()) }
    }

    private fun params(): PictureInPictureParams {
        val (w, h) = Playback.videoSize()
        val ratio = clamp(if (w > 0 && h > 0) Rational(w, h) else Rational(16, 9))
        val b = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(
                listOf(
                    action(BACK, R.drawable.ic_act_back10, "Reculer de 10 secondes", 1),
                    if (playing) action(TOGGLE, R.drawable.ic_act_pause, "Pause", 2) else action(TOGGLE, R.drawable.ic_act_play, "Lecture", 2),
                    action(FORWARD, R.drawable.ic_act_fwd10, "Avancer de 10 secondes", 3),
                ),
            )
        bounds?.let { b.setSourceRectHint(fitted(it, ratio)) }
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(auto).setSeamlessResizeEnabled(true)
        return b.build()
    }

    private fun action(what: String, icon: Int, label: String, code: Int): RemoteAction {
        val intent = Intent(ACTION).setPackage(activity.packageName).putExtra(WHAT, what)
        val pending = PendingIntent.getBroadcast(activity, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return RemoteAction(Icon.createWithResource(activity, icon), label, label, pending)
    }

    companion object {
        private const val ACTION = "app.lumo.MINI_WINDOW"
        private const val WHAT = "what"
        private const val BACK = "back"
        private const val TOGGLE = "toggle"
        private const val FORWARD = "forward"

        /** Android refuses shapes wider than 2.39:1 (or taller than 1:2.39). */
        fun clamp(r: Rational): Rational = when {
            r.toFloat() > 2.39f -> Rational(239, 100)
            r.toFloat() < 1 / 2.39f -> Rational(100, 239)
            else -> r
        }

        /** The picture inside [box] (the video is fitted, with black bands around). */
        fun fitted(box: Rect, ratio: Rational): Rect {
            val r = ratio.toFloat()
            if (box.width() <= 0 || box.height() <= 0) return box
            return if (box.width().toFloat() / box.height() > r) {
                val w = (box.height() * r).toInt()
                val left = box.left + (box.width() - w) / 2
                Rect(left, box.top, left + w, box.bottom)
            } else {
                val h = (box.width() / r).toInt()
                val top = box.top + (box.height() - h) / 2
                Rect(box.left, top, box.right, top + h)
            }
        }
    }
}
