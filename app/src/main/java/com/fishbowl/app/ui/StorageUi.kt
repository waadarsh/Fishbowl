package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class FolderChip(val label: String, val path: String, val selected: Boolean)

data class StorageDrive(
    val name: String,
    val type: String,
    val path: String,
    val inUse: Boolean,
    val capacity: String?,
    val usedFraction: Float,
    val folders: List<FolderChip>,
)

data class SavedPath(val path: String, val status: String, val tone: Tone)

/** What the media storage screen shows. The activity checks the drives and writes the results here. */
class StorageUi {
    var hasPermission by mutableStateOf(true)
    var activePath by mutableStateOf("")
    var activeStatus by mutableStateOf("")
    var activeTone by mutableStateOf(Tone.MUTED)
    var copied by mutableStateOf(false)
    var drives by mutableStateOf(emptyList<StorageDrive>())
    var saved by mutableStateOf(emptyList<SavedPath>())
}

interface StorageActions {
    fun close()
    fun grantAccess()
    fun enterPath()
    fun copyActivePath()
    fun openWebUi()
    fun purgeOrphans()
    fun selectPath(path: String)
    fun browseFolder()
    fun removeSaved(path: String)
}
