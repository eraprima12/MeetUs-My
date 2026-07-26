package com.secoms.meetus.domain.model

sealed interface CallState {
    object Idle : CallState
    object Connecting : CallState
    data class Connected(val roomName: String) : CallState
    object Ended : CallState
    data class Failed(val error: String) : CallState
}
