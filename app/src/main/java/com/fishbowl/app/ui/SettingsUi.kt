package com.fishbowl.app.ui

import com.fishbowl.app.VideoSupport
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class SliceKind { RUNTIME, DATA, CACHE }

data class StorageSlice(
    val kind: SliceKind,
    val title: String,
    val detail: String,
    val size: String,
    val percent: Int,
    val fraction: Float,
)

data class Drive(val name: String, val path: String, val readOnly: Boolean, val stats: String, val usedFraction: Float?)

data class Permissions(
    val storage: Boolean,
    val battery: Boolean,
    val notifications: Boolean,
    val allGranted: Boolean,
    val nextLabel: String,
    /** Whether Android lets the server show as a Live Update; null where it has no such thing. */
    val liveUpdate: Boolean?,
)

data class Account(val name: String, val admin: Boolean, val hasPassword: Boolean)

data class ServerVersion(val id: String, val name: String, val version: String, val notes: String, val badge: String)

enum class RuntimeTone { OK, BUSY, FAILED }

/** What the Settings screen shows. The activity owns the logic and writes the results here. */
class SettingsUi {
    var autoStart by mutableStateOf(false)
    var webTheme by mutableStateOf(true)

    var storageTitle by mutableStateOf("Pocketfin storage")
    var storageSubtitle by mutableStateOf("Calculating storage breakdown…")
    var storage by mutableStateOf(emptyList<StorageSlice>())
    var drives by mutableStateOf(emptyList<Drive>())
    var syncing by mutableStateOf(false)

    var permissions by mutableStateOf<Permissions?>(null)
    var accounts by mutableStateOf<List<Account>?>(null)
    var videoChip by mutableStateOf(false)
    var videoFormats by mutableStateOf(emptyList<VideoSupport.Format>())
    var memoryProfile by mutableStateOf("auto")
    var memorySummary by mutableStateOf("")

    var remoteAccess by mutableStateOf(RemoteAccess(installed = false, url = null))
    var beta by mutableStateOf(false)
    /** Set to open Software updates and scroll to it; cleared once shown. */
    var showUpdates by mutableStateOf(false)
    var updatePhase by mutableStateOf(UpdatePhase.IDLE)
    var updateTitle by mutableStateOf("")
    var updateDetail by mutableStateOf("")
    var updateProgress by mutableFloatStateOf(0f)
    var updateSize by mutableStateOf("")
    var updateNotes by mutableStateOf("")
    var updateButton by mutableStateOf<String?>(null)
    var forceDownloadButton by mutableStateOf<String?>(null)
    var versions by mutableStateOf(emptyList<ServerVersion>())

    var backupStatus by mutableStateOf("")
    var backupFolder by mutableStateOf("")

    var detectDownloads by mutableStateOf(false)
    var keepScreenOn by mutableStateOf(false)

    var runtimeStatus by mutableStateOf("")
    var runtimeTone by mutableStateOf(RuntimeTone.OK)
    var retryVisible by mutableStateOf(false)
    var runtimeIdle by mutableStateOf(true)

    var appVersion by mutableStateOf("")
    var packageName by mutableStateOf("")
}

interface SettingsActions {
    fun setAutoStart(on: Boolean)
    fun addQuickSettingsTile()

    fun openMediaStorage()
    fun clearCache()
    fun showDatabaseBreakdown()
    fun showCacheBreakdown()
    fun syncStorage()

    fun sectionOpened(section: SettingsSection)
    fun grantNextPermission()
    fun grantStorage()
    fun grantBattery()
    fun grantNotifications()
    fun openLiveUpdateSettings()
    fun openBackgroundSettings()

    fun refreshAccounts()
    fun setAccountPassword(username: String)
    fun resetAccountPassword(username: String)

    fun runDiagnostics()
    fun setVideoChip(on: Boolean)
    fun setWebTheme(on: Boolean)
    fun setMemoryProfile(key: String)
    fun showBenchmarks()

    fun setBetaChannel(beta: Boolean)
    fun runUpdateAction()
    fun openTailscale()
    fun copyRemoteAddress()
    fun cancelUpdate()
    fun forceDownload()
    fun showCompatibility()

    fun exportBackup()
    fun restoreBackup()
    fun resetJellyfin()

    fun openMovieImporter()
    fun setDetectDownloads(on: Boolean)
    fun setKeepScreenOn(on: Boolean)
    fun editTmdbKey()

    fun retrySetup()
    fun viewSetup()
    fun reinstallRuntime()
    fun showLicenses()

    fun openGithub()
    fun reportBug()
}

/** Whether the Tailscale app is there, and the server's address over it while it is connected. */
data class RemoteAccess(val installed: Boolean, val url: String?)

enum class SettingsSection { REMOTE, PERMISSIONS, SECURITY, PLAYBACK, MEMORY, UPDATES, BACKUP, IMPORTER, ABOUT }
