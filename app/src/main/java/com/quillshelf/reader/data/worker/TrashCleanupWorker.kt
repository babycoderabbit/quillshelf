package com.quillshelf.reader.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quillshelf.reader.data.repository.TrashRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Periodically permanently deletes TrashRecords older than 7 days along with
 * their physical files in the app-managed trash directory.
 */
@HiltWorker
class TrashCleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val trashRepository: TrashRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val cutoffTimestamp = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETENTION_DAYS)
        return runCatching {
            trashRepository.purgeExpiredTrash(cutoffTimestamp)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "quillshelf_trash_cleanup"
        private const val RETENTION_DAYS = 7L
    }
}
