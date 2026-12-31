package com.devakhi.app.core

/** Keep Persian as the default independent of device language. */
internal fun localText(fa: String, en: String): String = if (Store.state.value.settings.english) en else fa
