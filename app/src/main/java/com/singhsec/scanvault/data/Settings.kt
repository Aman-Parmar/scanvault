package com.singhsec.scanvault.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

data class AppSettings(
    val onboarded: Boolean = false,
    val darkMode: String = "SYSTEM",      // SYSTEM | LIGHT | DARK
    val lockEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val autoLockMinutes: Int = 5,
    val flagSecure: Boolean = false,
    val remindersEnabled: Boolean = true,
    val reminderDays: Int = 30,
    val isProCached: Boolean = false,
)

class SettingsStore(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val darkMode = stringPreferencesKey("darkMode")
        val lockEnabled = booleanPreferencesKey("lockEnabled")
        val pinHash = stringPreferencesKey("pinHash")
        val pinSalt = stringPreferencesKey("pinSalt")
        val autoLock = intPreferencesKey("autoLockMinutes")
        val flagSecure = booleanPreferencesKey("flagSecure")
        val reminders = booleanPreferencesKey("remindersEnabled")
        val reminderDays = intPreferencesKey("reminderDays")
        val pro = booleanPreferencesKey("isProCached")
    }
    val flow: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(
            onboarded = p[K.onboarded] ?: false,
            darkMode = p[K.darkMode] ?: "SYSTEM",
            lockEnabled = p[K.lockEnabled] ?: false,
            pinHash = p[K.pinHash] ?: "",
            pinSalt = p[K.pinSalt] ?: "",
            autoLockMinutes = p[K.autoLock] ?: 5,
            flagSecure = p[K.flagSecure] ?: false,
            remindersEnabled = p[K.reminders] ?: true,
            reminderDays = p[K.reminderDays] ?: 30,
            isProCached = p[K.pro] ?: false,
        )
    }
    suspend fun setOnboarded() = context.store.edit { it[K.onboarded] = true }
    suspend fun setDarkMode(v: String) = context.store.edit { it[K.darkMode] = v }
    suspend fun setLock(enabled: Boolean, hash: String = "", salt: String = "") =
        context.store.edit { it[K.lockEnabled] = enabled; it[K.pinHash] = hash; it[K.pinSalt] = salt }
    suspend fun setAutoLock(min: Int) = context.store.edit { it[K.autoLock] = min }
    suspend fun setFlagSecure(v: Boolean) = context.store.edit { it[K.flagSecure] = v }
    suspend fun setReminders(v: Boolean, days: Int) =
        context.store.edit { it[K.reminders] = v; it[K.reminderDays] = days }
    suspend fun setProCached(v: Boolean) = context.store.edit { it[K.pro] = v }
}
