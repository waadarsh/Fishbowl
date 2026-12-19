package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ServerStatus { STOPPED, STARTING, RUNNING, STOPPING, FAILED }

data class Endpoint(val label: String, val value: String, val copyText: String?)

data class StartupStep(val label: String, val done: Boolean, val active: Boolean)

data class Startup(val title: String, val finished: Boolean, val steps: List<StartupStep>)

data class ErrorReport(
    val category: String,
    val what: String,
    val why: String,
    val fix: String,
    val raw: String,
    val storageFull: Boolean,
)

data class PasswordReset(val user: String, val pin: String, val expires: String)

/** What the Home screen shows. The activity owns the server logic and writes the results here. */
class HomeUi {
    var dark by mutableStateOf(true)
    var version by mutableStateOf("")
    var tab by mutableIntStateOf(0)
    var navVisible by mutableStateOf(true)

    var status by mutableStateOf(ServerStatus.STOPPED)
    var statusTitle by mutableStateOf("Server stopped")
    var uptime by mutableStateOf("")

    var endpoints by mutableStateOf(emptyList<Endpoint>())
    var account by mutableStateOf<Endpoint?>(null)

    var openVisible by mutableStateOf(false)
    var openReady by mutableStateOf(false)
    var startLabel by mutableStateOf("Start server")
    var startEnabled by mutableStateOf(true)
    var stopEnabled by mutableStateOf(false)
    var restartEnabled by mutableStateOf(false)
    var resetCrashLabel by mutableStateOf<String?>(null)
    var reinstallVisible by mutableStateOf(false)
    var reinstallEnabled by mutableStateOf(true)

    var startup by mutableStateOf<Startup?>(null)
    var error by mutableStateOf<ErrorReport?>(null)
    var passwordReset by mutableStateOf<PasswordReset?>(null)

    /** Empty until the first reading, and while Home is not on screen. */
    var vitals by mutableStateOf(emptyList<VitalCard>())
}

interface HomeActions {
    fun selectTab(tab: Int)
    fun openJellyfin()
    fun startServer()
    fun restartServer()
    fun stopServer()
    fun resetCrashLoop()
    fun reinstallRuntime()
    fun openMovieImporter()
    fun openMediaStorage()
    fun copy(label: String, text: String)
    fun dismissError()
    fun copyDiagnostics()
    fun clearCache()
    fun openStorageSettings()
    fun openPasswordResetPage()
    fun dismissPasswordReset()
}

/** One Vitals card. progress is 0 to 1 for the ring around the icon, or null when there is no ring to show. */
data class VitalCard(
    val id: String,
    val label: String,
    val value: String,
    val sub: String,
    val progress: Float?,
)
