package com.devakhi.app.engine

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Sounds
import com.devakhi.app.core.Store
import java.io.File
import kotlin.math.roundToInt

/** Sound and vibration of the ringing session, or of a preview in the editor. */
@SuppressLint("StaticFieldLeak")
object RingPlayer {
    private const val TICK = 250L
    private const val DUCK_MILLIS = 20_000L
    private const val DUCKED = 0.25f
    private const val CALL_QUIET_MILLIS = 90_000L
    private const val MOTOR_HOLD_MILLIS = 3_000L

    private val handler = Handler(Looper.getMainLooper())
    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var context: Context? = null
    private var player: MediaPlayer? = null
    private var alarm: Alarm? = null
    private var startedAt = 0L
    private var duckUntil = 0L
    private var callSince = 0L
    private var motorHeldUntil = 0L
    private var focus: AudioFocusRequest? = null
    private var previewing = false

    /** Starts the current session's sound. Does nothing if it is already playing. */
    fun start(anyContext: Context) {
        val session = Store.state.value.session?.takeIf { it.phase == Phase.RINGING } ?: return
        if (!previewing && alarm == session.alarm && player != null) return
        val changed = alarm != null && !previewing
        release()
        // Before the first unlock only this context can read the user's own sound.
        val app = anyContext.applicationContext.createDeviceProtectedStorageContext()
        context = app
        alarm = session.alarm
        startedAt = SystemClock.elapsedRealtime()
        if (!changed) duckUntil = 0
        val audio = audio(app)
        if (Store.state.value.savedVolume == null) {
            Store.update { it.copy(savedVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)) }
        }
        holdVolume(app, session.alarm)
        requestFocus(audio)
        player = open(app, session.alarm)
        if (session.alarm.vibrate) vibrate(app)
        handler.post(tick)
    }

    /** Stops everything and gives the user their own alarm volume back. */
    fun stop(anyContext: Context) {
        if (previewing) return
        release()
        val volume = Store.state.value.savedVolume ?: return
        setVolume(audio(anyContext), volume)
        Store.update { it.copy(savedVolume = null) }
    }

    fun holdMotor() {
        if (alarm?.vibrate != true) return
        if (motorHeldUntil == 0L) context?.getSystemService(Vibrator::class.java)?.cancel()
        motorHeldUntil = SystemClock.elapsedRealtime() + MOTOR_HOLD_MILLIS
    }

    fun duck() {
        duckUntil = SystemClock.elapsedRealtime() + DUCK_MILLIS
    }

    /** Plays the sound of [alarm] in the editor, at its volume, without touching the session. */
    fun preview(anyContext: Context, alarm: Alarm) {
        if (Store.state.value.session?.phase == Phase.RINGING) return
        release()
        previewing = true
        val app = anyContext.applicationContext.createDeviceProtectedStorageContext()
        player = open(app, alarm)?.apply {
            val level = alarm.volume / 100f
            setVolume(level, level)
        }
        handler.postDelayed({ stopPreview() }, 12_000)
    }

    fun stopPreview() {
        if (previewing) release()
    }

    private val tick = object : Runnable {
        override fun run() {
            val app = context ?: return
            val current = alarm ?: return
            val now = SystemClock.elapsedRealtime()
            val fade = current.fadeInSeconds * 1000f
            val faded = if (fade <= 0) 1f else (0.08f + 0.92f * (now - startedAt) / fade).coerceAtMost(1f)
            val level = when {
                quietForCall(audio(app)) -> 0.1f
                now < duckUntil && !current.evil -> minOf(faded, DUCKED)
                else -> faded
            }
            runCatching { player?.setVolume(level, level) }
            if (current.evil) holdVolume(app, current)
            if (motorHeldUntil != 0L && now >= motorHeldUntil) {
                motorHeldUntil = 0
                vibrate(app)
            }
            handler.postDelayed(this, TICK)
        }
    }

    /**
     * True for the first moments of a call. Not longer: a call that was slept through, or a mode
     * that an app left behind, must not keep the alarm quiet.
     */
    fun quietForCall(audio: AudioManager): Boolean {
        if (audio.mode == AudioManager.MODE_NORMAL) {
            callSince = 0
            return false
        }
        val now = SystemClock.elapsedRealtime()
        if (callSince == 0L) callSince = now
        return now - callSince < CALL_QUIET_MILLIS
    }

    /** The user's file, else a bundled tone, else whatever the phone has. */
    private fun open(context: Context, alarm: Alarm): MediaPlayer? {
        val custom = alarm.customSoundFile?.takeIf { alarm.sound == Sounds.CUSTOM }
        if (custom != null) {
            val file = File(Store.soundsDir(), custom)
            play(context, alarm) { setDataSource(file.path) }?.let { return it }
        }
        play(context, alarm) {
            context.resources.openRawResourceFd(Sounds.byKey(alarm.sound).res).use {
                setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
        }?.let { return it }
        val system = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return null
        return play(context, alarm) { setDataSource(context, system) }
    }

    private fun play(context: Context, alarm: Alarm, source: MediaPlayer.() -> Unit): MediaPlayer? {
        val media = MediaPlayer()
        return try {
            media.setAudioAttributes(attributes)
            media.source()
            media.isLooping = true
            media.setOnErrorListener { failed, what, extra ->
                Log.e("RingPlayer", "player error $what $extra")
                if (failed === player) {
                    // The decoder died in the middle of ringing: go on with a bundled tone.
                    failed.release()
                    player = open(context, alarm.copy(sound = Sounds.DEFAULT))
                }
                true
            }
            media.prepare()
            media.setVolume(0.08f, 0.08f)
            media.start()
            media
        } catch (e: Exception) {
            Log.e("RingPlayer", "cannot play", e)
            media.release()
            null
        }
    }

    private fun holdVolume(context: Context, alarm: Alarm) {
        val audio = audio(context)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val wanted = (max * alarm.volume / 100f).roundToInt().coerceIn(1, max)
        if (audio.getStreamVolume(AudioManager.STREAM_ALARM) != wanted) setVolume(audio, wanted)
    }

    private fun setVolume(audio: AudioManager, volume: Int) {
        // Refused in "total silence" mode, which the user has to change.
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0) }
            .onFailure { Log.w("RingPlayer", "volume refused", it) }
    }

    private fun requestFocus(audio: AudioManager) {
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes).build().also { audio.requestAudioFocus(it) }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        val pattern = VibrationEffect.createWaveform(longArrayOf(0, 700, 400, 700, 900), 0)
        runCatching { vibrator.vibrate(pattern, attributes) }
    }

    private fun release() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        context?.let { app ->
            app.getSystemService(Vibrator::class.java)?.cancel()
            focus?.let { audio(app).abandonAudioFocusRequest(it) }
        }
        focus = null
        callSince = 0
        alarm = null
        context = null
        previewing = false
        motorHeldUntil = 0
    }

    private fun audio(context: Context) = context.applicationContext.getSystemService(AudioManager::class.java)
}
