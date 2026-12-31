package com.devakhi.app.engine

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.ServiceCompat
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Store
import com.devakhi.app.ring.RingActivity

/** Keeps the process alive and the sound playing for as long as the session is ringing. */
class RingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null
    private var hiddenSince = 0L
    private var beats = 0

    private val beat = object : Runnable {
        override fun run() {
            // Applies the automatic stop and pushes the watchdog alarm further into the future.
            if (++beats % BEATS_PER_SYNC == 0) {
                wakeLock?.acquire(MAX_WAKE)
                Engine.sync(this@RingService)
            }
            if (Store.state.value.session?.phase != Phase.RINGING) return
            bringBackScreen()
            handler.postDelayed(this, BEAT)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        val session = Store.state.value.session
        // startForeground has to follow every startForegroundService, even when there is nothing to do.
        val foreground = goForeground()
        if (session?.phase != Phase.RINGING) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!foreground) Notifications.ringWithoutService(this)
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "devakhi:ring")
                .apply {
                    setReferenceCounted(false)
                    acquire(MAX_WAKE)
                }
            handler.postDelayed(beat, BEAT)
            showScreen()
        }
        running = this
        RingPlayer.start(this)
        return START_STICKY
    }

    private fun goForeground(): Boolean {
        val playback = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        if (Build.VERSION.SDK_INT < 34) return goForeground(playback)
        // A started foreground service must reach the foreground, so a refused type is not the end.
        return goForeground(ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) || goForeground(playback)
    }

    private fun goForeground(type: Int): Boolean = try {
        ServiceCompat.startForeground(
            this, Notifications.RING_ID, Notifications.ringing(this, Store.state.value.session), type,
        )
        true
    } catch (e: RuntimeException) {
        Log.e("RingService", "startForeground refused", e)
        false
    }

    /**
     * The full-screen notification opens the ring screen when the phone is locked. While the phone
     * is in use Android only allows this with the "display over other apps" permission.
     */
    private fun showScreen() {
        runCatching { startActivity(RingActivity.intent(this)) }
    }

    /** Leaving the ring screen does not help: it comes back, but not in the first moments of a call. */
    private fun bringBackScreen() {
        val now = System.currentTimeMillis()
        val inCall = RingPlayer.quietForCall(getSystemService(AudioManager::class.java))
        if (RingActivity.visible || inCall) {
            hiddenSince = 0
            return
        }
        if (hiddenSince == 0L) hiddenSince = now
        val patience = if (Store.state.value.session?.alarm?.evil == true) 8_000 else 20_000
        if (now - hiddenSince < patience) return
        hiddenSince = 0
        if (Settings.canDrawOverlays(this)) showScreen() else Notifications.remind(this)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        running = null
        super.onDestroy()
    }

    companion object {
        private const val BEAT = 2_000L
        private const val MAX_WAKE = 3 * 60 * 60_000L

        private const val BEATS_PER_SYNC = 15

        @SuppressLint("StaticFieldLeak")
        private var running: RingService? = null
        val isRunning: Boolean get() = running != null

        fun intent(context: Context) = Intent(context, RingService::class.java)

        /**
         * Only stops a service that has reached the foreground. Stopping one that is still starting
         * would crash the app; that one sees for itself that nothing is ringing any more.
         */
        fun stop() {
            running?.let {
                ServiceCompat.stopForeground(it, ServiceCompat.STOP_FOREGROUND_REMOVE)
                it.stopSelf()
            }
            running = null
        }
    }
}
