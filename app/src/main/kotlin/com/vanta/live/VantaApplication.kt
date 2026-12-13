package com.vanta.live

import android.app.Application
import android.content.Context
import com.vanta.live.data.ProjectStore
import com.vanta.live.data.RecordingsRepository
import com.vanta.live.data.SettingsStore

class VantaApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Background trimming precedes most process kills; flush the debounced
        // project write and any queued recording index write while we still can.
        container.projectStore.flush()
        container.recordingsRepository.flush()
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val projectStore: ProjectStore = ProjectStore(appContext)
    val recordingsRepository: RecordingsRepository = RecordingsRepository(appContext)
    val settingsStore: SettingsStore = SettingsStore(appContext)
}
