package com.devakhi.app.engine

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.AppState
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Store
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** The engine against Android's own services, as far as Robolectric imitates them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EngineTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val alarm = Alarm(hour = 7, minute = 0, missions = listOf(MissionConfig(MissionType.MATH)))
    private val session get() = Store.state.value.session

    @Before fun clean() {
        reload { it.deleteRecursively() }
        Store.update { AppState() }
    }

    @After fun quiet() {
        RingPlayer.stop(app)
        RingService.stop()
    }

    private fun reload(change: (File) -> Unit = {}) {
        Store.resetForTest()
        app.createDeviceProtectedStorageContext().filesDir.let { change(it); it.mkdirs() }
        Store.init(app)
    }

    /** As if the alarm had been set earlier and its time had come. */
    private fun fire(a: Alarm = alarm) {
        val id = Engine.save(app, a)
        Store.update { s ->
            s.copy(alarms = s.alarms.map { if (it.id == id) it.copy(armedAt = System.currentTimeMillis() - 1) else it })
        }
        AlarmReceiver().onReceive(app, Intent())
    }

    @Test fun savingSchedulesAnAlarmClock() {
        val id = Engine.save(app, alarm)
        val next = shadowOf(alarms).scheduledAlarms.single()
        assertNotNull(next.alarmClockInfo)
        assertEquals(Store.state.value.alarms.single { it.id == id }.armedAt, next.triggerAtMs)
        Engine.setEnabled(app, id, false)
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
    }

    @Test fun editingTheLabelKeepsASkippedDay() {
        val daily = alarm.copy(days = (1..7).toSet())
        val id = Engine.save(app, daily)
        Engine.skipNext(app, id)
        val skipped = Store.state.value.alarms.single()
        Engine.save(app, skipped.copy(label = "تازه"))
        assertEquals(skipped.skipUntil, Store.state.value.alarms.single().skipUntil)
        Engine.save(app, skipped.copy(minute = 1))
        assertEquals(0L, Store.state.value.alarms.single().skipUntil)
    }

    @Test fun firingStartsTheServiceAndTheWatchdog() {
        fire()
        assertEquals(Phase.RINGING, session?.phase)
        assertEquals(RingService::class.java.name, shadowOf(app).nextStartedService.component?.className)
        assertEquals("watchdog", 1, shadowOf(alarms).scheduledAlarms.size)
    }

    @Test fun rebootRestoresTheSchedule() {
        Engine.save(app, alarm.copy(days = (1..7).toSet()))
        shadowOf(alarms).scheduledAlarms.toList().forEach { alarms.cancel(it.operation!!) }
        reload()
        SystemReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertEquals(1, shadowOf(alarms).scheduledAlarms.size)
    }

    @Test fun ringingSurvivesAProcessDeath() {
        fire()
        reload()
        while (shadowOf(app).nextStartedService != null) Unit
        AlarmReceiver().onReceive(app, Intent())
        assertNotNull(shadowOf(app).nextStartedService)
    }

    @Test fun volumeIsGivenBack() {
        val audio = app.getSystemService(AudioManager::class.java)
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 2, 0)
        fire(alarm.copy(volume = 100))
        RingPlayer.start(app)
        assertEquals(audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), audio.getStreamVolume(AudioManager.STREAM_ALARM))
        Engine.missionDone(app)
        assertNull(session)
        assertEquals(2, audio.getStreamVolume(AudioManager.STREAM_ALARM))
    }

    @Test fun snoozeIsScheduledAndShown() {
        fire()
        Engine.snooze(app)
        assertEquals(session!!.nextAt, shadowOf(alarms).scheduledAlarms.single().triggerAtMs)
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        assertTrue(shown.isNotEmpty() && shown.all { it.actions.isNullOrEmpty() })
    }

    @Test fun backupReplacesABrokenFile() {
        Engine.save(app, alarm.copy(label = "مهم"))
        reload { File(it, "state.json").writeText("{ broken") }
        assertEquals("مهم", Store.state.value.alarms.single().label)
    }

    @Test fun losingBothFilesIsNotSilent() {
        Engine.save(app, alarm)
        reload { dir -> dir.listFiles()!!.filter { it.isFile }.forEach { it.writeText("x") } }
        assertTrue(Store.state.value.dataLost)
    }

}
