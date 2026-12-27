package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UnitSystem
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.Period

private val Context.dataStore by preferencesDataStore(name = "qorepulse_prefs")

enum class BiologicalSex(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other"),
    UNSPECIFIED("Prefer not to say")
}

enum class FitnessFocus(val label: String, val subtitle: String) {
    GENERAL("Overall Wellness", "Balanced steps, sleep & vitals"),
    ACTIVITY("Active Fitness", "Higher daily steps & cardio"),
    SLEEP("Better Sleep", "Recovery & consistent rest"),
    VITALS("Heart & Vitals", "RHR, HRV, SpO₂ & trends")
}

data class UserProfile(
    val name: String = "",
    val age: Int = 25,
    val dateOfBirthIso: String = "",
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val heightCm: Double = 100.0,
    val weightKg: Double = 50.0,
    val focus: FitnessFocus = FitnessFocus.GENERAL,
    val onboardingCompleted: Boolean = false
) {
    companion object {
        fun parseDateOfBirth(iso: String): LocalDate? =
            iso.trim().takeIf { it.isNotEmpty() }?.let { raw ->
                runCatching { LocalDate.parse(raw) }.getOrNull()
            }

        fun calculateAgeYears(dob: LocalDate, today: LocalDate = LocalDate.now()): Int {
            if (dob.isAfter(today)) return 0
            return Period.between(dob, today).years.coerceAtLeast(0)
        }
    }
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val selectedSource: String? = null,
    val stepGoal: Int = 8000,
    val sleepGoalMinutes: Int = 480,
    val lastSyncMillis: Long? = null,
    val backgroundSyncEnabled: Boolean = false,
    val syncIntervalHours: Int = 6,
    val lastBackgroundSyncMillis: Long? = null,
    val notificationsEnabled: Boolean = false,
    val notifyGoalReached: Boolean = true,
    val notifyBackgroundSync: Boolean = true,
    val notifyAiCoach: Boolean = true,
    val lastStepGoalNotifiedDateIso: String? = null,
    val aiCoachBriefingJson: String? = null,
    val lastAiCoachGeneratedMillis: Long? = null,
    val lastAiCoachNotifiedMillis: Long? = null,
    val aiCoachConsentAccepted: Boolean = false,
    val aiCoachConsentUpdatedMillis: Long? = null,
    val aiCoachKeyStatus: String? = null,
    val githubRepoSlug: String = com.example.data.update.DEFAULT_UPDATES_REPO_SLUG,
    val autoCheckUpdates: Boolean = true,
    val installedReleaseTag: String? = null,
    val skippedReleaseTag: String? = null,
    val pendingInstallTag: String? = null,
    val pendingInstallStartedMillis: Long? = null,
    val lastUpdateCheckMillis: Long? = null,
    val profile: UserProfile = UserProfile()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val SELECTED_SOURCE = stringPreferencesKey("selected_source")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val SLEEP_GOAL_MIN = intPreferencesKey("sleep_goal_min")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val BACKGROUND_SYNC_ENABLED = booleanPreferencesKey("background_sync_enabled")
        val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")
        val LAST_BACKGROUND_SYNC_MILLIS = longPreferencesKey("last_background_sync_millis")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_GOAL_REACHED = booleanPreferencesKey("notify_goal_reached")
        val NOTIFY_BACKGROUND_SYNC = booleanPreferencesKey("notify_background_sync")
        val NOTIFY_AI_COACH = booleanPreferencesKey("notify_ai_coach")
        val LAST_GOAL_NOTIFIED_DATE = stringPreferencesKey("last_goal_notified_date")
        val AI_COACH_BRIEFING_JSON = stringPreferencesKey("ai_coach_briefing_json")
        val LAST_AI_COACH_GENERATED_MILLIS = longPreferencesKey("last_ai_coach_generated_millis")
        val LAST_AI_COACH_NOTIFIED_MILLIS = longPreferencesKey("last_ai_coach_notified_millis")
        val AI_COACH_CONSENT_ACCEPTED = booleanPreferencesKey("ai_coach_consent_accepted")
        val AI_COACH_CONSENT_UPDATED_MILLIS = longPreferencesKey("ai_coach_consent_updated_millis")
        val AI_COACH_KEY_STATUS = stringPreferencesKey("ai_coach_key_status")
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val INSTALLED_RELEASE_TAG = stringPreferencesKey("installed_release_tag")
        val SKIPPED_RELEASE_TAG = stringPreferencesKey("skipped_release_tag")
        val PENDING_INSTALL_TAG = stringPreferencesKey("pending_install_tag")
        val PENDING_INSTALL_STARTED_MILLIS = longPreferencesKey("pending_install_started_millis")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")

        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_AGE = intPreferencesKey("profile_age")
        val PROFILE_DOB = stringPreferencesKey("profile_dob")
        val PROFILE_SEX = stringPreferencesKey("profile_sex")
        val PROFILE_HEIGHT_CM = doublePreferencesKey("profile_height_cm")
        val PROFILE_WEIGHT_KG = doublePreferencesKey("profile_weight_kg")
        val PROFILE_FOCUS = stringPreferencesKey("profile_focus")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs: Preferences ->
        val storedDobIso = prefs[Keys.PROFILE_DOB].orEmpty()
        val parsedDob = UserProfile.parseDateOfBirth(storedDobIso)
        val resolvedAge = if (parsedDob != null) {
            UserProfile.calculateAgeYears(parsedDob).coerceIn(10, 110)
        } else {
            prefs[Keys.PROFILE_AGE] ?: 25
        }
        val profile = UserProfile(
            name = prefs[Keys.PROFILE_NAME].orEmpty(),
            age = resolvedAge,
            dateOfBirthIso = storedDobIso,
            sex = prefs[Keys.PROFILE_SEX]
                ?.let { runCatching { BiologicalSex.valueOf(it) }.getOrNull() }
                ?: BiologicalSex.UNSPECIFIED,
            heightCm = prefs[Keys.PROFILE_HEIGHT_CM] ?: 100.0,
            weightKg = prefs[Keys.PROFILE_WEIGHT_KG] ?: 50.0,
            focus = prefs[Keys.PROFILE_FOCUS]
                ?.let { runCatching { FitnessFocus.valueOf(it) }.getOrNull() }
                ?: FitnessFocus.GENERAL,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            unitSystem = prefs[Keys.UNIT_SYSTEM]
                ?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() }
                ?: UnitSystem.METRIC,
            selectedSource = prefs[Keys.SELECTED_SOURCE]?.takeIf { it.isNotBlank() },
            stepGoal = prefs[Keys.STEP_GOAL] ?: 8000,
            sleepGoalMinutes = prefs[Keys.SLEEP_GOAL_MIN] ?: 480,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS],
            backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: false,
            syncIntervalHours = (prefs[Keys.SYNC_INTERVAL_HOURS] ?: 6).coerceIn(1, 24),
            lastBackgroundSyncMillis = prefs[Keys.LAST_BACKGROUND_SYNC_MILLIS],
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notifyGoalReached = prefs[Keys.NOTIFY_GOAL_REACHED] ?: true,
            notifyBackgroundSync = prefs[Keys.NOTIFY_BACKGROUND_SYNC] ?: true,
            notifyAiCoach = prefs[Keys.NOTIFY_AI_COACH] ?: true,
            lastStepGoalNotifiedDateIso = prefs[Keys.LAST_GOAL_NOTIFIED_DATE],
            aiCoachBriefingJson = prefs[Keys.AI_COACH_BRIEFING_JSON]?.takeIf { it.isNotBlank() },
            lastAiCoachGeneratedMillis = prefs[Keys.LAST_AI_COACH_GENERATED_MILLIS],
            lastAiCoachNotifiedMillis = prefs[Keys.LAST_AI_COACH_NOTIFIED_MILLIS],
            aiCoachConsentAccepted = prefs[Keys.AI_COACH_CONSENT_ACCEPTED] ?: false,
            aiCoachConsentUpdatedMillis = prefs[Keys.AI_COACH_CONSENT_UPDATED_MILLIS],
            aiCoachKeyStatus = prefs[Keys.AI_COACH_KEY_STATUS]?.takeIf { it.isNotBlank() },
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG]
                ?.takeIf { it.isNotBlank() && !it.equals("Gonerishith/QorePulse-Updates", ignoreCase = true) }
                ?: com.example.data.update.DEFAULT_UPDATES_REPO_SLUG,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            installedReleaseTag = prefs[Keys.INSTALLED_RELEASE_TAG]?.takeIf { it.isNotBlank() },
            skippedReleaseTag = prefs[Keys.SKIPPED_RELEASE_TAG]?.takeIf { it.isNotBlank() },
            pendingInstallTag = prefs[Keys.PENDING_INSTALL_TAG]?.takeIf { it.isNotBlank() },
            pendingInstallStartedMillis = prefs[Keys.PENDING_INSTALL_STARTED_MILLIS],
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK_MILLIS],
            profile = profile
        )
    }

    suspend fun saveProfile(
        profile: UserProfile,
        stepGoal: Int,
        sleepGoalMinutes: Int,
        unitSystem: UnitSystem? = null
    ) {
        context.dataStore.edit {
            it[Keys.PROFILE_NAME] = profile.name.trim()
            it[Keys.PROFILE_AGE] = profile.age.coerceIn(10, 110)
            if (profile.dateOfBirthIso.isNotBlank()) {
                it[Keys.PROFILE_DOB] = profile.dateOfBirthIso.trim()
            } else {
                it.remove(Keys.PROFILE_DOB)
            }
            it[Keys.PROFILE_SEX] = profile.sex.name
            it[Keys.PROFILE_HEIGHT_CM] = profile.heightCm.coerceIn(80.0, 250.0)
            it[Keys.PROFILE_WEIGHT_KG] = profile.weightKg.coerceIn(25.0, 300.0)
            it[Keys.PROFILE_FOCUS] = profile.focus.name
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.STEP_GOAL] = stepGoal.coerceIn(1000, 50000)
            it[Keys.SLEEP_GOAL_MIN] = sleepGoalMinutes.coerceIn(240, 720)
            if (unitSystem != null) it[Keys.UNIT_SYSTEM] = unitSystem.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.dataStore.edit { it[Keys.UNIT_SYSTEM] = unitSystem.name }
    }

    suspend fun setSelectedSource(packageName: String?) {
        context.dataStore.edit {
            if (packageName.isNullOrBlank()) it.remove(Keys.SELECTED_SOURCE)
            else it[Keys.SELECTED_SOURCE] = packageName
        }
    }

    suspend fun setStepGoal(goal: Int) {
        context.dataStore.edit { it[Keys.STEP_GOAL] = goal.coerceIn(1000, 50000) }
    }

    suspend fun setSleepGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SLEEP_GOAL_MIN] = minutes.coerceIn(240, 720) }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_SYNC_ENABLED] = enabled }
    }

    suspend fun setSyncIntervalHours(hours: Int) {
        context.dataStore.edit { it[Keys.SYNC_INTERVAL_HOURS] = hours.coerceIn(1, 24) }
    }

    suspend fun setLastBackgroundSyncMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKGROUND_SYNC_MILLIS] = millis }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotifyGoalReached(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_GOAL_REACHED] = enabled }
    }

    suspend fun setNotifyBackgroundSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_BACKGROUND_SYNC] = enabled }
    }

    suspend fun setNotifyAiCoach(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_AI_COACH] = enabled }
    }

    suspend fun setLastStepGoalNotifiedDateIso(dateIso: String) {
        context.dataStore.edit { it[Keys.LAST_GOAL_NOTIFIED_DATE] = dateIso }
    }

    suspend fun saveAiCoachBriefing(briefingJson: String, generatedAtMillis: Long) {
        context.dataStore.edit {
            it[Keys.AI_COACH_BRIEFING_JSON] = briefingJson
            it[Keys.LAST_AI_COACH_GENERATED_MILLIS] = generatedAtMillis
        }
    }

    suspend fun setLastAiCoachNotifiedMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_AI_COACH_NOTIFIED_MILLIS] = millis }
    }

    suspend fun setAiCoachConsent(accepted: Boolean, updatedAtMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[Keys.AI_COACH_CONSENT_ACCEPTED] = accepted
            it[Keys.AI_COACH_CONSENT_UPDATED_MILLIS] = updatedAtMillis
        }
    }

    suspend fun setAiCoachKeyStatus(status: String?) {
        context.dataStore.edit {
            if (status.isNullOrBlank()) it.remove(Keys.AI_COACH_KEY_STATUS)
            else it[Keys.AI_COACH_KEY_STATUS] = status
        }
    }

    suspend fun setGithubRepoSlug(slug: String) {
        context.dataStore.edit {
            val trimmed = slug.trim()
            if (trimmed.isEmpty()) it.remove(Keys.GITHUB_REPO_SLUG)
            else it[Keys.GITHUB_REPO_SLUG] = trimmed
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setSkippedReleaseTag(tag: String?) {
        context.dataStore.edit {
            if (tag.isNullOrBlank()) it.remove(Keys.SKIPPED_RELEASE_TAG)
            else it[Keys.SKIPPED_RELEASE_TAG] = tag
        }
    }

    suspend fun setPendingInstall(tag: String?, startedAtMillis: Long?) {
        context.dataStore.edit {
            if (tag.isNullOrBlank() || startedAtMillis == null) {
                it.remove(Keys.PENDING_INSTALL_TAG)
                it.remove(Keys.PENDING_INSTALL_STARTED_MILLIS)
            } else {
                it[Keys.PENDING_INSTALL_TAG] = tag
                it[Keys.PENDING_INSTALL_STARTED_MILLIS] = startedAtMillis
            }
        }
    }

    suspend fun markInstalledRelease(tag: String) {
        context.dataStore.edit {
            it[Keys.INSTALLED_RELEASE_TAG] = tag
            it.remove(Keys.PENDING_INSTALL_TAG)
            it.remove(Keys.PENDING_INSTALL_STARTED_MILLIS)
            it.remove(Keys.SKIPPED_RELEASE_TAG)
        }
    }

    suspend fun setLastUpdateCheckMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MILLIS] = millis }
    }
}
