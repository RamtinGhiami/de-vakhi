package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.MissionConfig

@Composable
internal fun BarcodeMission(config: MissionConfig, scope: MissionScope, room: Dp, onBroken: () -> Unit) {
    var wrongCode by remember { mutableStateOf<String?>(null) }
    BarcodeScanner(
        onCode = { code ->
            if (code == config.barcode) {
                scope.onDone()
            } else if (code != wrongCode) {
                // Only a new code is an effort; a camera left in front of one is not.
                wrongCode = code
                scope.onActivity()
            }
        },
        onFailure = onBroken,
        modifier = Modifier
            .fillMaxWidth()
            .height((room - 110.dp).coerceIn(220.dp, 400.dp))
            .clip(MaterialTheme.shapes.large),
    )
    Hint(
        if (wrongCode == null) localText("بارکدی رو که ثبت کردی بگیر جلوی دوربین", "Show the saved barcode") else localText("این یکی نیست، همون که ثبت کردی", "Try the original barcode"),
        warning = wrongCode != null,
    )
}
