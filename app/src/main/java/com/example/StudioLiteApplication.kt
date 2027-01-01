// Application-level container wiring Room, DataStore, OkHttp traffic proxy, and repository singletons.
package com.example

import android.app.Application
import com.example.data.local.PreferencesStore
import com.example.data.local.StudioLiteDatabase
import com.example.data.network.TrafficProxyEngine
import com.example.data.repository.StudioLiteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class StudioLiteApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: StudioLiteRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = StudioLiteDatabase.getInstance(this)
        val preferencesStore = PreferencesStore(this)
        lateinit var repoRef: StudioLiteRepository
        val proxyEngine = TrafficProxyEngine(this) { log ->
            repoRef.recordLog(log)
        }
        repoRef = StudioLiteRepository(
            dao = database.studioLiteDao(),
            prefs = preferencesStore,
            proxyEngine = proxyEngine,
            scope = appScope,
        )
        repository = repoRef
    }
}
