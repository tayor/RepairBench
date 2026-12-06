package app.repairbench.android.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.repairbench.android.domain.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "repairbench_prefs")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val highResPhotos: Boolean = false,
    val autoPurgePasscodeOnDelivery: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val autoLockTimeoutMinutes: Int = 1,
    val backupReminderDays: Int = 14,
    val lastBackupTimestamp: Long = 0L,
    val ticketsSinceLastBackup: Int = 0,
    val intakeDraftJson: String = ""
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIGH_RES_PHOTOS = booleanPreferencesKey("high_res_photos")
        val AUTO_PURGE_PASSCODE = booleanPreferencesKey("auto_purge_passcode")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val AUTO_LOCK_TIMEOUT = intPreferencesKey("auto_lock_timeout_min")
        val BACKUP_REMINDER_DAYS = intPreferencesKey("backup_reminder_days")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val TICKETS_SINCE_BACKUP = intPreferencesKey("tickets_since_backup")
        val INTAKE_DRAFT_JSON = stringPreferencesKey("intake_draft_json")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = AppThemeMode.fromString(prefs[Keys.THEME_MODE]),
            highResPhotos = prefs[Keys.HIGH_RES_PHOTOS] ?: false,
            autoPurgePasscodeOnDelivery = prefs[Keys.AUTO_PURGE_PASSCODE] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            autoLockTimeoutMinutes = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: 1,
            backupReminderDays = prefs[Keys.BACKUP_REMINDER_DAYS] ?: 14,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            ticketsSinceLastBackup = prefs[Keys.TICKETS_SINCE_BACKUP] ?: 0,
            intakeDraftJson = prefs[Keys.INTAKE_DRAFT_JSON] ?: ""
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHighResPhotos(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_RES_PHOTOS] = enabled }
    }

    suspend fun setAutoPurgePasscode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PURGE_PASSCODE] = enabled }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setAutoLockTimeoutMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT] = minutes }
    }

    suspend fun setBackupReminderDays(days: Int) {
        context.dataStore.edit { it[Keys.BACKUP_REMINDER_DAYS] = days }
    }

    suspend fun recordBackupCompleted(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[Keys.LAST_BACKUP_TS] = timestamp
            it[Keys.TICKETS_SINCE_BACKUP] = 0
        }
    }

    suspend fun incrementTicketsSinceBackup() {
        context.dataStore.edit {
            val current = it[Keys.TICKETS_SINCE_BACKUP] ?: 0
            it[Keys.TICKETS_SINCE_BACKUP] = current + 1
        }
    }

    suspend fun saveIntakeDraft(json: String) {
        context.dataStore.edit { it[Keys.INTAKE_DRAFT_JSON] = json }
    }

    suspend fun clearIntakeDraft() {
        context.dataStore.edit { it[Keys.INTAKE_DRAFT_JSON] = "" }
    }
}
