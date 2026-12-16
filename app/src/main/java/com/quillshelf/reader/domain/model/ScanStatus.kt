package com.quillshelf.reader.domain.model

sealed interface ScanStatus {
    data object Idle : ScanStatus
    data object Scanning : ScanStatus
    data class Success(
        val addedCount: Int,
        val updatedCount: Int,
        val removedCount: Int,
        val totalCount: Int,
        val timestamp: Long
    ) : ScanStatus
    data class Error(val message: String) : ScanStatus
}
