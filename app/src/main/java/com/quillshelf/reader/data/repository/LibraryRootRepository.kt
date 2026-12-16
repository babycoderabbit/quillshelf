package com.quillshelf.reader.data.repository

import android.net.Uri
import com.quillshelf.reader.domain.model.ScanStatus
import kotlinx.coroutines.flow.Flow

interface LibraryRootRepository {
    val libraryRootUri: Flow<String?>
    val lastScanTimestamp: Flow<Long?>
    val hasValidPermission: Flow<Boolean>
    val scanStatus: Flow<ScanStatus>

    fun isAllFilesAccessGranted(): Boolean
    suspend fun setLibraryRoot(treeUri: Uri)
    suspend fun enableFullDeviceScan()
    fun triggerManualScan()
    suspend fun startObservingFolderChanges()
    fun stopObservingFolderChanges()
}
