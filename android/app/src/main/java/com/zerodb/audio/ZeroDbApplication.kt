package com.zerodb.audio

import android.app.Application
import com.zerodb.audio.presentation.ZeroDbAppContainer

/**
 * Application-scoped DI root so audio playback and library caches survive Activity recreation.
 */
class ZeroDbApplication : Application() {
    lateinit var container: ZeroDbAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = ZeroDbAppContainer(this)
    }
}
