package com.example

import android.app.Application

class SlideCastApplication : Application() {
    lateinit var sessionManager: RemoteSessionManager
        private set

    override fun onCreate() {
        super.onCreate()
        sessionManager = RemoteSessionManager(this)
    }
}
