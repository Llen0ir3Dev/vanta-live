package com.vanta.live

import android.app.Application
import android.content.Context
import com.vanta.live.data.ProjectStore
import com.vanta.live.data.RecordingsRepository

class VantaApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val projectStore: ProjectStore = ProjectStore(appContext)
    val recordingsRepository: RecordingsRepository = RecordingsRepository(appContext)
}
