package com.quillshelf.reader.data.repository

import android.net.Uri
import com.quillshelf.reader.domain.model.ScanStatus
import kotlinx.coroutines.flow.Flow

interface LibraryRootRepository {
    val libraryRootUri: Flow<String?>
    val lastScanTimestamp: Flow<Long?>
    val hasValidPermission: Flow<Boolean>
    val scanStatus: Flow<ScanStatus>

    suspend fun setLibraryRoot(treeUri: Uri)
    fun triggerManualScan()
    suspend fun startObservingFolderChanges()
    fun stopObservingFolderChanges()
}
