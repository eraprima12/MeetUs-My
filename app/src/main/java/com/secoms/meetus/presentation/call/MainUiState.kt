package com.secoms.meetus.presentation.call

enum class DashboardTab {
    MEET_CHAT,
    MEETINGS,
    SETTINGS
}

data class CallConfig(
    val roomId: String,
    val displayName: String = "MeetUs User",
    val isAudioMuted: Boolean = false,
    val isVideoMuted: Boolean = false,
    val serverUrl: String = "https://meet.jit.si"
)

sealed interface MainUiState {
    object Idle : MainUiState
    data class Connecting(val config: CallConfig) : MainUiState
    data class Connected(val roomName: String) : MainUiState
    object PermissionDenied : MainUiState
    data class Error(val message: String) : MainUiState
}

