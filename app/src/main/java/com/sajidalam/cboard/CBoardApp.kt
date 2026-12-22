package com.sajidalam.cboard

import android.app.Application
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.PrefsManager

/**
 * Application entry point for CBoard.
 * Initializes local storage safely and enforces configured clipboard retention.
 */
class CBoardApp : Application() {

    lateinit var prefs: PrefsManager
        private set

    lateinit var clipboardDb: ClipboardDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(this)
        clipboardDb = ClipboardDatabase.getInstance(this, prefs)

        try {
            val days = prefs.retentionDays
            if (days in 1..7) {
                clipboardDb.deleteOlderThanDays(days = days, protectPinned = prefs.protectPinnedOnClear)
            }
        } catch (_: Throwable) {
            // Do not crash IME startup if storage is temporarily unavailable
        }
    }
}
