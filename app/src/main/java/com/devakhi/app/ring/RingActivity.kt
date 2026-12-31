package com.devakhi.app.ring

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ui.DeVakhiTheme
import com.devakhi.app.ui.design.AppSystemBars

/** Shown over the lock screen while a session exists. It only displays the session; [Engine] owns it. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        Engine.sync(this)
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            val session = state.session
            val ringing = session?.phase == Phase.RINGING || session?.phase == Phase.CHECK_ASK
            LaunchedEffect(ringing) {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (ringing) window.addFlags(flag) else window.clearFlags(flag)
            }
            DeVakhiTheme(state.settings.theme, state.settings.lightHour, state.settings.darkHour, state.settings.english) {
                AppSystemBars()
                BackHandler(enabled = ringing) { }
                RingScreen(session = session, settings = state.settings, onClose = ::finishAndRemoveTask)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        visible = false
        super.onStop()
    }

    /** The volume keys do nothing while the alarm rings. */
    // Lint mistakes this Activity method for a library-internal one.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        if (volume && Store.state.value.session?.phase == Phase.RINGING) return true
        return super.dispatchKeyEvent(event)
    }

    companion object {
        var visible = false
            private set

        fun intent(context: Context): Intent = Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
