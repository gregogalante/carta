package com.gregoriogalante.carta

import android.service.dreams.DreamService
import android.text.format.DateFormat
import android.widget.TextClock
import java.util.Locale

/** Screen saver: the time and date set like a printed page. */
class PageDreamService : DreamService() {

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false // Any touch wakes the phone.
        isFullscreen = true
        isScreenBright = false
        setContentView(R.layout.dream_page)
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM")
        findViewById<TextClock>(R.id.date).apply {
            format12Hour = pattern
            format24Hour = pattern
        }
    }
}
