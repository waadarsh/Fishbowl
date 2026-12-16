package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A video found in Downloads. [key] is its address, which identifies it to the activity. */
data class ScanItem(
    val key: String,
    val name: String,
    val isTv: Boolean,
    val details: String,
    val from: String,
    val to: String,
)

data class ImportEntry(
    val title: String,
    val operation: String,
    val status: String,
    val tone: Tone,
    val from: String?,
    val to: String,
    val error: String?,
)

/** What the movie importer shows. The activity scans and imports and writes the results here. */
class ImporterUi {
    var moviesDir by mutableStateOf("")
    var tvDir by mutableStateOf("")
    var detect by mutableStateOf(false)
    var keepScreenOn by mutableStateOf(false)
    var scanMessage by mutableStateOf("Tap Scan Downloads to search for downloaded videos.")
    var found by mutableStateOf(emptyList<ScanItem>())
    var history by mutableStateOf(emptyList<ImportEntry>())
}

interface ImporterActions {
    fun close()
    fun chooseVideo()
    fun scanDownloads()
    fun setDetect(on: Boolean)
    fun setKeepScreenOn(on: Boolean)
    fun review(key: String)
    fun clearHistory()
}
