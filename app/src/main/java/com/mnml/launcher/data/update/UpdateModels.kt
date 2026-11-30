package com.mnml.launcher.data.update

import androidx.compose.runtime.Immutable

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val isPrerelease: Boolean = false
)

@Immutable
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(val release: ReleaseInfo) : UpdateStatus
    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus {
        val progress: Float
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        val percent: Int
            get() = (progress * 100f).toInt().coerceIn(0, 100)
    }

    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean = false
    ) : UpdateStatus

    data class Error(val message: String) : UpdateStatus
}
