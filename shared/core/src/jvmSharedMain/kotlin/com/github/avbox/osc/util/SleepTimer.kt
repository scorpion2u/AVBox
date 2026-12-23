package com.github.avbox.osc.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SleepTimerState(val minutes: Int = 0, val deadlineMillis: Long = 0L)

object SleepTimer {

    const val END_OF_EPISODE = -1

    val OPTIONS: List<Int> = listOf(0, 15, 30, 60, 90, END_OF_EPISODE)

    private val mutableState = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = mutableState.asStateFlow()

    fun start(minutes: Int) {
        mutableState.value = if (minutes == END_OF_EPISODE) {
            SleepTimerState(END_OF_EPISODE)
        } else if (minutes <= 0) {
            SleepTimerState()
        } else {
            SleepTimerState(minutes, System.currentTimeMillis() + minutes * 60_000L)
        }
    }

    fun clear() = start(0)
}
