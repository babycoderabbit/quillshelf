package com.quillshelf.reader.data.scanner

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.quillshelf.reader.data.preferences.LibraryPreferencesDataStore
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.saf.SafLibraryManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull

@HiltWorker
class LibraryScanWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val preferencesDataStore: LibraryPreferencesDataStore,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val safLibraryManager: SafLibraryManager,
    private val librarySynchronizer: LibrarySynchronizer,
    private val scanScheduler: LibraryScanScheduler
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        var rootUri = preferencesDataStore.libraryRootUri.firstOrNull()
        if (rootUri.isNullOrBlank() && safLibraryManager.isAllFilesAccessGranted()) {
            rootUri = SafLibraryManager.FULL_DEVICE_SCAN_URI
            preferencesDataStore.setLibraryRootUri(rootUri)
        }
        if (rootUri.isNullOrBlank() || !safLibraryManager.hasValidReadPermission(rootUri)) {
            return Result.failure(
                workDataOf(KEY_ERROR to "Library folder permission is missing or invalid.")
            )
        }

        return try {
            val timestamp = System.currentTimeMillis()
            val syncResult = librarySynchronizer.sync(
                treeUriString = rootUri,
                nowMillis = timestamp
            )
            preferencesDataStore.recordScanCompleted(timestamp)
            if (readerPreferencesDataStore.settings.first().autoStartScan) {
                scanScheduler.scheduleContentObserverScan(rootUri)
            }

            Result.success(
                workDataOf(
                    KEY_ADDED_COUNT to syncResult.addedCount,
                    KEY_UPDATED_COUNT to syncResult.updatedCount,
                    KEY_REMOVED_COUNT to syncResult.removedCount,
                    KEY_TOTAL_COUNT to syncResult.totalCount,
                    KEY_TIMESTAMP to timestamp
                )
            )
        } catch (e: Exception) {
            Result.failure(
                workDataOf(KEY_ERROR to (e.message ?: "Unknown error during library scan."))
            )
        }
    }

    companion object {
        const val KEY_ADDED_COUNT = "added_count"
        const val KEY_UPDATED_COUNT = "updated_count"
        const val KEY_REMOVED_COUNT = "removed_count"
        const val KEY_TOTAL_COUNT = "total_count"
        const val KEY_TIMESTAMP = "timestamp"
        const val KEY_ERROR = "error"
    }
}
