package com.quillshelf.reader.data.scanner

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.domain.model.ScanStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryScanScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val safLibraryManager: SafLibraryManager
) {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun enqueueImmediateScan() {
        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
        workManager.enqueueUniqueWork(
            IMMEDIATE_SCAN_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueBackgroundScanIfIdle() {
        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
        workManager.enqueueUniqueWork(
            IMMEDIATE_SCAN_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun schedulePeriodicBackgroundScan() {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<LibraryScanWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_SCAN_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicBackgroundScan() {
        workManager.cancelUniqueWork(PERIODIC_SCAN_WORK_NAME)
    }

    fun cancelObserverScan() {
        workManager.cancelUniqueWork(OBSERVER_SCAN_WORK_NAME)
    }

    fun scheduleContentObserverScan(treeUriString: String) {
        val childrenUri = safLibraryManager.buildChildrenUri(treeUriString) ?: return
        val constraints = Constraints.Builder()
            .addContentUriTrigger(childrenUri, true)
            .setTriggerContentUpdateDelay(2, TimeUnit.SECONDS)
            .setTriggerContentMaxDelay(10, TimeUnit.SECONDS)
            .build()

        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>()
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniqueWork(
            OBSERVER_SCAN_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelScheduledScans() {
        workManager.cancelUniqueWork(IMMEDIATE_SCAN_WORK_NAME)
        workManager.cancelUniqueWork(OBSERVER_SCAN_WORK_NAME)
        workManager.cancelUniqueWork(PERIODIC_SCAN_WORK_NAME)
    }

    fun observeScanStatus(): Flow<ScanStatus> {
        return combine(
            workManager.getWorkInfosForUniqueWorkFlow(IMMEDIATE_SCAN_WORK_NAME),
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_SCAN_WORK_NAME)
        ) { immediateInfos, periodicInfos ->
            val immediateStatus = immediateInfos.firstOrNull().toScanStatus(isPeriodic = false)
            val periodicStatus = periodicInfos.firstOrNull().toScanStatus(isPeriodic = true)

            when {
                immediateStatus is ScanStatus.Scanning || periodicStatus is ScanStatus.Scanning ->
                    ScanStatus.Scanning
                immediateStatus is ScanStatus.Success && periodicStatus is ScanStatus.Success ->
                    if (periodicStatus.timestamp > immediateStatus.timestamp) periodicStatus else immediateStatus
                immediateStatus is ScanStatus.Success -> immediateStatus
                periodicStatus is ScanStatus.Success -> periodicStatus
                immediateStatus is ScanStatus.Error -> immediateStatus
                periodicStatus is ScanStatus.Error -> periodicStatus
                else -> ScanStatus.Idle
            }
        }
    }

    private fun WorkInfo?.toScanStatus(isPeriodic: Boolean = false): ScanStatus {
        if (this == null) return ScanStatus.Idle
        return when (state) {
            WorkInfo.State.RUNNING -> ScanStatus.Scanning

            WorkInfo.State.ENQUEUED,
            WorkInfo.State.BLOCKED -> if (isPeriodic) ScanStatus.Idle else ScanStatus.Scanning

            WorkInfo.State.SUCCEEDED -> ScanStatus.Success(
                addedCount = outputData.getInt(LibraryScanWorker.KEY_ADDED_COUNT, 0),
                updatedCount = outputData.getInt(LibraryScanWorker.KEY_UPDATED_COUNT, 0),
                removedCount = outputData.getInt(LibraryScanWorker.KEY_REMOVED_COUNT, 0),
                totalCount = outputData.getInt(LibraryScanWorker.KEY_TOTAL_COUNT, 0),
                timestamp = outputData.getLong(LibraryScanWorker.KEY_TIMESTAMP, 0L)
            )

            WorkInfo.State.FAILED -> ScanStatus.Error(
                outputData.getString(LibraryScanWorker.KEY_ERROR) ?: "Library scan failed."
            )

            WorkInfo.State.CANCELLED -> ScanStatus.Idle
        }
    }

    private companion object {
        const val IMMEDIATE_SCAN_WORK_NAME = "quillshelf_immediate_library_scan"
        const val OBSERVER_SCAN_WORK_NAME = "quillshelf_content_observer_library_scan"
        const val PERIODIC_SCAN_WORK_NAME = "quillshelf_periodic_library_scan"
    }
}
