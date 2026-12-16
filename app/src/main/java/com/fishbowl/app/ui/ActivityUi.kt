package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LogFilter(val label: String) { ALL("All"), ERROR("Errors"), WARNING("Warnings"), INFO("Info") }

enum class LogLevel { ERROR, WARNING, INFO, DEBUG }

data class LogLine(val level: LogLevel, val text: String)

/** What the Activity screen shows. The activity reads the log and writes it here. */
class ActivityUi {
    var filter by mutableStateOf(LogFilter.ALL)
    var autoScroll by mutableStateOf(true)
    var lines by mutableStateOf(emptyList<LogLine>())

    /** Shown in place of the log when there are no lines. */
    var emptyText by mutableStateOf("")
    var status by mutableStateOf("")

    /** Raised to ask the log to jump to its newest line. */
    var jump by mutableIntStateOf(0)
}

interface ActivityActions {
    fun setLogFilter(filter: LogFilter)
    fun toggleAutoScroll()
    fun copyLogs()
    fun clearLogs()
}
