package com.quillshelf.reader.data.repository

import android.net.Uri
import com.quillshelf.reader.data.preferences.LibraryPreferencesDataStore
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.data.scanner.LibraryFolderObserver
import com.quillshelf.reader.data.scanner.LibraryScanScheduler
import com.quillshelf.reader.domain.model.ScanStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRootRepositoryImpl @Inject constructor(
    private val preferencesDataStore: LibraryPreferencesDataStore,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore,
    private val safLibraryManager: SafLibraryManager,
    private val scanScheduler: LibraryScanScheduler,
    private val folderObserver: LibraryFolderObserver
) : LibraryRootRepository {

    override val libraryRootUri: Flow<String?> = preferencesDataStore.libraryRootUri

    override val lastScanTimestamp: Flow<Long?> = preferencesDataStore.lastScanTimestamp

    override val hasValidPermission: Flow<Boolean> =
        preferencesDataStore.libraryRootUri.map { uri ->
            safLibraryManager.hasValidReadPermission(uri) ||
                (uri == null && safLibraryManager.isAllFilesAccessGranted())
        }

    override val scanStatus: Flow<ScanStatus> = scanScheduler.observeScanStatus()

    override fun isAllFilesAccessGranted(): Boolean = safLibraryManager.isAllFilesAccessGranted()

    override suspend fun setLibraryRoot(treeUri: Uri) {
        val previousUri = preferencesDataStore.libraryRootUri.firstOrNull()
        safLibraryManager.takePersistableReadPermission(treeUri)

        val newUriString = treeUri.toString()
        if (previousUri != null && previousUri != newUriString) {
            folderObserver.stopObserving()
            safLibraryManager.releasePersistableReadPermission(previousUri)
        }

        preferencesDataStore.setLibraryRootUri(newUriString)
        folderObserver.startObserving(newUriString)
        scanScheduler.scheduleContentObserverScan(newUriString)
        scanScheduler.enqueueImmediateScan()
    }

    override suspend fun enableFullDeviceScan() {
        val previousUri = preferencesDataStore.libraryRootUri.firstOrNull()
        if (previousUri != null && previousUri != SafLibraryManager.FULL_DEVICE_SCAN_URI) {
            folderObserver.stopObserving()
            safLibraryManager.releasePersistableReadPermission(previousUri)
        }
        preferencesDataStore.setLibraryRootUri(SafLibraryManager.FULL_DEVICE_SCAN_URI)
        // Use KEEP so rapid ON_RESUME / permission callbacks never cancel an active scan.
        scanScheduler.enqueueBackgroundScanIfIdle()
        val autoStartScan = readerPreferencesDataStore.settings.first().autoStartScan
        if (autoStartScan) {
            scanScheduler.schedulePeriodicBackgroundScan()
        }
    }

    override fun triggerManualScan() {
        scanScheduler.enqueueImmediateScan()
    }

    override suspend fun startObservingFolderChanges() {
        val autoStartScan = readerPreferencesDataStore.settings.first().autoStartScan
        if (!autoStartScan) {
            folderObserver.stopObserving()
            scanScheduler.cancelObserverScan()
            scanScheduler.cancelPeriodicBackgroundScan()
            return
        }

        val rootUri = preferencesDataStore.libraryRootUri.firstOrNull()
        if (safLibraryManager.isAllFilesAccessGranted()) {
            if (rootUri == null) {
                enableFullDeviceScan()
            } else if (rootUri == SafLibraryManager.FULL_DEVICE_SCAN_URI) {
                scanScheduler.enqueueBackgroundScanIfIdle()
            }
            scanScheduler.schedulePeriodicBackgroundScan()
            if (rootUri != null && rootUri != SafLibraryManager.FULL_DEVICE_SCAN_URI) {
                folderObserver.startObserving(rootUri)
                scanScheduler.scheduleContentObserverScan(rootUri)
            }
            return
        }
        if (rootUri != null &&
            rootUri != SafLibraryManager.FULL_DEVICE_SCAN_URI &&
            safLibraryManager.hasValidReadPermission(rootUri)
        ) {
            folderObserver.startObserving(rootUri)
            scanScheduler.scheduleContentObserverScan(rootUri)
            scanScheduler.schedulePeriodicBackgroundScan()
        }
    }

    override fun stopObservingFolderChanges() {
        folderObserver.stopObserving()
    }
}
