package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ImportPage { SOURCE, RESULTS, REVIEW, IMPORTING, DONE }

/** Whether none, some or all of a group is ticked. */
enum class Ticked { NONE, SOME, ALL }

/** One video in the results. [key] is its address. [from] and [to] show only after a tap. */
data class ResultRow(
    val key: String,
    val label: String,
    val detail: String,
    val checked: Boolean,
    val open: Boolean,
    val from: String,
    val to: String,
)

/** One season of a show, or all the films. */
data class ResultGroup(
    val id: String,
    val title: String,
    val detail: String,
    val ticked: Ticked,
    val expanded: Boolean,
    val rows: List<ResultRow>,
)

/** A name to check before importing: a whole show, or one film. */
data class ReviewEntry(
    val id: String,
    val detail: String,
    val name: String,
    val year: String,
    val isTv: Boolean,
    /** Set when this is a single file, so it can be changed between film and episode. */
    val single: Boolean,
    val season: String,
    val episode: String,
    val example: String,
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
    var page by mutableStateOf(ImportPage.SOURCE)
    var moviesDir by mutableStateOf("")
    var tvDir by mutableStateOf("")
    var detect by mutableStateOf(false)
    var keepScreenOn by mutableStateOf(false)
    var history by mutableStateOf(emptyList<ImportEntry>())

    var sourceName by mutableStateOf("")
    var resultNote by mutableStateOf("")
    var searching by mutableStateOf(false)
    var groups by mutableStateOf(emptyList<ResultGroup>())
    var selection by mutableStateOf("")
    var selectedCount by mutableIntStateOf(0)

    var review by mutableStateOf(emptyList<ReviewEntry>())
    var move by mutableStateOf(false)
    var conflict by mutableIntStateOf(0)
    var spaceLine by mutableStateOf("")
    var spaceShort by mutableStateOf(false)

    var percent by mutableIntStateOf(0)
    var progressTitle by mutableStateOf("")
    var progressDetail by mutableStateOf("")
    var cancelling by mutableStateOf(false)

    var summaryTitle by mutableStateOf("")
    var summaryLines by mutableStateOf(emptyList<String>())
}

interface ImporterActions {
    fun close()
    fun back()
    fun scanDownloads()
    fun chooseFolder()
    fun chooseFiles()
    fun setDetect(on: Boolean)
    fun setKeepScreenOn(on: Boolean)
    fun clearHistory()
    fun setChecked(key: String, on: Boolean)
    fun setGroupChecked(id: String, on: Boolean)
    fun setAllChecked(on: Boolean)
    fun toggleGroup(id: String)
    fun toggleRow(key: String)
    fun review()
    fun setName(id: String, name: String)
    fun setYear(id: String, year: String)
    fun setSeason(id: String, season: String)
    fun setEpisode(id: String, episode: String)
    fun setIsTv(id: String, tv: Boolean)
    fun setMove(move: Boolean)
    fun setConflict(choice: Int)
    fun startImport()
    fun cancelImport()
    fun done()
}
