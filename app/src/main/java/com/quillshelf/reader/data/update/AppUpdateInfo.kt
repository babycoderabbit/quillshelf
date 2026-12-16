package com.quillshelf.reader.data.update

data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)
