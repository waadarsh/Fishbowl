package com.fishbowl.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class StepState { PENDING, ACTIVE, DONE }

/** What the setup screen shows. Permissions come from [SettingsUi]. */
class SetupUi {
    var detail by mutableStateOf("Preparing runtime environment...")
    var detailTone by mutableStateOf(Tone.MUTED)
    var percent by mutableIntStateOf(0)
    var failed by mutableStateOf(false)
    val steps = mutableStateListOf(StepState.PENDING, StepState.PENDING, StepState.PENDING, StepState.PENDING, StepState.PENDING)
    var preflight by mutableStateOf("")
    var log by mutableStateOf("Initializing unpacker engine...")
    var dismissVisible by mutableStateOf(false)

    fun setStep(index: Int, state: StepState) {
        steps[index] = state
    }
}

interface SetupActions {
    fun dismissSetup()
    fun retryFailedSetup()
    fun reinstallRuntime()
    fun grantNextPermission()
    fun requestSetupStorage()
    fun requestSetupBattery()
    fun requestSetupNotifications()
    fun requestSetupBackground()
}
