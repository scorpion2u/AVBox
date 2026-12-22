package com.github.avbox.osc.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SleepTimerState(val minutes: Int = 0, val deadlineMillis: Long = 0L)

object SleepTimer {

    val OPTIONS: List<Int> = listOf(0, 15, 30, 60, 90)

    private val mutableState = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = mutableState.asStateFlow()

    fun start(minutes: Int) {
        mutableState.value = if (minutes <= 0) {
            SleepTimerState()
        } else {
            SleepTimerState(minutes, System.currentTimeMillis() + minutes * 60_000L)
        }
    }

    fun clear() = start(0)
}
