package com.devakhi.app.ui

import android.app.NotificationManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {
    @Test fun doNotDisturbThatSilencesAlarms() {
        val alarms = NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
        assertTrue(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_NONE, null))
        assertTrue(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_PRIORITY, 0))
        assertFalse(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_PRIORITY, alarms))
        assertFalse(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_PRIORITY, null))
        assertFalse(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_ALARMS, 0))
        assertFalse(Health.mutesAlarms(NotificationManager.INTERRUPTION_FILTER_ALL, null))
    }
}
