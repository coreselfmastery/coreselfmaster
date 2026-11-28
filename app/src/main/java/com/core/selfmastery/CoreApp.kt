package com.core.selfmastery

import android.app.Application
import com.core.selfmastery.di.AppContainer

class CoreApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
