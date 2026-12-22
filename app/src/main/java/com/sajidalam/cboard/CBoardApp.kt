package com.sajidalam.cboard

import android.app.Application
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.PrefsManager

/**
 * Application entry point for CBoard — ColorOS Keyboard by @thesajidalam.
 * Performs lightweight startup initialization and honors optional 1–7 day
 * clipboard auto-clean retention rules.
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

        if (prefs.autoCleanEnabled) {
            clipboardDb.deleteOlderThanDays(
                days = prefs.autoCleanDays.coerceIn(1, 7),
                protectPinned = prefs.protectPinnedOnClear
            )
        }
    }
}
