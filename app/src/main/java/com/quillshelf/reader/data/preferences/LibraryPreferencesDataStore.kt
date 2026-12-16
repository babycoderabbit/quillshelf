package com.quillshelf.reader.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    val libraryRootUri: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LIBRARY_ROOT_URI]
    }

    val lastScanTimestamp: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_SCAN_TIMESTAMP]
    }

    val hasCompletedInitialScan: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HAS_COMPLETED_INITIAL_SCAN] ?: false
    }

    suspend fun setLibraryRootUri(uri: String?) {
        dataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(KEY_LIBRARY_ROOT_URI)
            } else {
                prefs[KEY_LIBRARY_ROOT_URI] = uri
            }
            prefs[KEY_HAS_COMPLETED_INITIAL_SCAN] = false
        }
    }

    suspend fun recordScanCompleted(timestamp: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SCAN_TIMESTAMP] = timestamp
            prefs[KEY_HAS_COMPLETED_INITIAL_SCAN] = true
        }
    }

    private companion object {
        val KEY_LIBRARY_ROOT_URI = stringPreferencesKey("library_root_uri")
        val KEY_LAST_SCAN_TIMESTAMP = longPreferencesKey("last_scan_timestamp")
        val KEY_HAS_COMPLETED_INITIAL_SCAN = booleanPreferencesKey("has_completed_initial_scan")
    }
}
