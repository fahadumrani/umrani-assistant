package com.umrani.assistant

import android.app.Application
import com.umrani.assistant.core.Prefs

class AssistantApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
