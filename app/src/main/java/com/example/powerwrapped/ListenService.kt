package com.example.powerwrapped

import android.app.*
import android.content.*
import android.os.*
import androidx.core.content.ContextCompat

/**
 * Poweramp's API is broadcast-based: it sends TRACK_CHANGED / STATUS_CHANGED intents.
 * Manifest receivers can't get these on modern Android, so a foreground service registers them at runtime.
 */
class ListenService : Service() {
    private lateinit var db: Db
    private var key: String? = null
    private var meta = Triple("Unknown", "Unknown", "")
    private var rowId = -1L
    private var acc = 0L
    private var since = 0L

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            i.getBundleExtra("track")?.let(::onTrack)
            if (i.action == STATUS && i.hasExtra("paused")) {
                if (i.getBooleanExtra("paused", true)) pause() else play()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        db = Db(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("log", "Listening log", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "log")
            .setContentTitle("Logging Poweramp listens")
            .setSmallIcon(android.R.drawable.ic_media_play).build())
        ContextCompat.registerReceiver(this, rx, IntentFilter().apply {
            addAction(TRACK); addAction(STATUS)
        }, ContextCompat.RECEIVER_EXPORTED)
    }

    private fun onTrack(t: Bundle) {
        val title = t.getString("title") ?: "Unknown"
        val artist = t.getString("artist") ?: "Unknown"
        val album = t.getString("album") ?: ""
        val k = "$artist|$title|$album"
        if (k == key) return                       // TRACK_CHANGED also fires on pause/resume
        val wasPlaying = since != 0L
        pause()
        key = k; meta = Triple(title, artist, album); rowId = -1; acc = 0
        if (wasPlaying) play()                     // auto-advance doesn't always send STATUS_CHANGED
    }

    private fun play() {
        if (key == null) return
        if (since == 0L) since = SystemClock.elapsedRealtime()
        if (rowId < 0) rowId = db.start(meta.first, meta.second, meta.third, System.currentTimeMillis())
    }

    private fun pause() {
        if (since != 0L) { acc += SystemClock.elapsedRealtime() - since; since = 0 }
        if (rowId >= 0) db.setMs(rowId, acc)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int) = START_STICKY
    override fun onBind(i: Intent?): IBinder? = null
    override fun onDestroy() { pause(); unregisterReceiver(rx); super.onDestroy() }

    companion object {
        const val TRACK = "com.maxmpz.audioplayer.TRACK_CHANGED"
        const val STATUS = "com.maxmpz.audioplayer.STATUS_CHANGED"
        fun start(c: Context) = ContextCompat.startForegroundService(c, Intent(c, ListenService::class.java))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { ListenService.start(c) }
}
