package com.quillshelf.reader

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.quillshelf.reader.data.backup.QuillshelfBackupManager
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.worker.AutoBackupWorker
import com.quillshelf.reader.data.worker.TrashCleanupWorker
import com.quillshelf.reader.di.ApplicationScope
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class QuillshelfApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var backupManager: QuillshelfBackupManager

    @Inject
    lateinit var readerPreferencesDataStore: ReaderPreferencesDataStore

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        schedulePeriodicTrashCleanup()
        ensureInitialAutoBackup()
    }

    private fun ensureInitialAutoBackup() {
        applicationScope.launch {
            runCatching {
                val settings = readerPreferencesDataStore.settings.first()
                if (settings.autoBackupEnabled) {
                    AutoBackupWorker.schedule(this@QuillshelfApplication, settings.backupFrequency)
                    if (!backupManager.hasAutoBackupFile() && backupManager.hasRestorableData()) {
                        backupManager.createAutoBackup(skipIfEmpty = true)
                    }
                } else {
                    AutoBackupWorker.cancel(this@QuillshelfApplication)
                }
            }
        }
    }

    /**
     * Schedules the daily trash cleanup with KEEP + 24h initial delay so overdue
     * items are NOT retroactively purged on app reopen; they wait for the next
     * regularly scheduled check.
     */
    private fun schedulePeriodicTrashCleanup() {
        val request = PeriodicWorkRequestBuilder<TrashCleanupWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            TrashCleanupWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
