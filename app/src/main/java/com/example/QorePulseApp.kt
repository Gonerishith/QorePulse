package com.example

import android.app.Application
import com.example.data.ai.AiCoachHistoryRepository
import com.example.data.ai.OpenRouterCoachService
import com.example.data.ble.BleDeviceRepository
import com.example.data.db.QoreDatabase
import com.example.data.health.HealthConnectManager
import com.example.data.health.HealthSyncScheduler
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.ExportRepository
import com.example.data.repository.HealthRepository
import com.example.data.sports.SportsSessionTracker
import com.example.data.update.GithubUpdateRepository

class AppContainer(val application: Application) {
    val database: QoreDatabase = QoreDatabase.getInstance(application)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(application)
    val healthConnectManager: HealthConnectManager = HealthConnectManager(application)
    val healthSyncScheduler: HealthSyncScheduler = HealthSyncScheduler(application)
    val healthRepository: HealthRepository = HealthRepository(
        dao = database.qoreDao(),
        healthConnect = healthConnectManager,
        prefs = preferences
    )
    val bleRepository: BleDeviceRepository = BleDeviceRepository(
        context = application,
        dao = database.qoreDao()
    )
    val sportsTracker: SportsSessionTracker = SportsSessionTracker(application)
    val exportRepository: ExportRepository = ExportRepository(
        context = application,
        dao = database.qoreDao()
    )
    val githubUpdateRepository: GithubUpdateRepository = GithubUpdateRepository(application)
    val aiCoachApiKeyProvider: com.example.data.ai.ApiKeyProvider =
        com.example.data.ai.SecureApiKeyStore(application)
    val aiCoachService: OpenRouterCoachService = OpenRouterCoachService(
        dao = database.qoreDao(),
        prefsRepo = preferences,
        apiKeyProvider = aiCoachApiKeyProvider
    )
    val aiCoachHistoryRepository: AiCoachHistoryRepository = AiCoachHistoryRepository(application)
}

class QorePulseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
