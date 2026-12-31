package com.devakhi.app.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType

internal fun Alarm.withMission(type: MissionType, change: (MissionConfig) -> MissionConfig): Alarm =
    copy(missions = missions.map { if (it.type == type) change(it) else it })

internal fun hasPermission(context: Context, name: String): Boolean =
    ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun EditorHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
