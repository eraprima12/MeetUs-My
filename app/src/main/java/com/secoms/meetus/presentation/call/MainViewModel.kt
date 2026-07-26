package com.secoms.meetus.presentation.call

import androidx.lifecycle.ViewModel
import com.secoms.meetus.domain.usecase.GetJitsiOptionsUseCase
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(
    private val getJitsiOptionsUseCase: GetJitsiOptionsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<MainUiState>(MainUiState.Idle)
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _isDarkMode = MutableStateFlow(true) // Dark Mode by Default for Dark Mockup Aesthetic
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _currentTab = MutableStateFlow(DashboardTab.MEET_CHAT)
    val currentTab: StateFlow<DashboardTab> = _currentTab.asStateFlow()

    fun toggleTheme() {
        _isDarkMode.value = !_isDarkMode.value
    }



    var userDisplayName: String = "MeetUs User"
        private set

    var customServerUrl: String = "https://jitsi.riot.im"
        private set

    val personalMeetingId: String = ((100..999).random().toString() + "-" + (100..999).random().toString() + "-" + (1000..9999).random().toString())

    fun selectTab(tab: DashboardTab) {
        _currentTab.value = tab
    }

    fun saveSettings(displayName: String, serverUrl: String) {
        if (displayName.isNotBlank()) {
            userDisplayName = displayName.trim()
        }
        if (serverUrl.isNotBlank()) {
            customServerUrl = serverUrl.trim()
        }
    }

    fun startMeeting(
        roomId: String,
        displayName: String = userDisplayName,
        isAudioMuted: Boolean = false,
        isVideoMuted: Boolean = false
    ) {
        val cleanRoomId = roomId.trim()
        if (cleanRoomId.isEmpty()) {
            _uiState.value = MainUiState.Error("Please enter a valid Meeting ID")
            return
        }

        val config = CallConfig(
            roomId = cleanRoomId,
            displayName = if (displayName.isNotBlank()) displayName else userDisplayName,
            isAudioMuted = isAudioMuted,
            isVideoMuted = isVideoMuted,
            serverUrl = customServerUrl
        )

        _uiState.value = MainUiState.Connecting(config)
    }

    fun onConnected(roomName: String) {
        _uiState.value = MainUiState.Connected(roomName)
    }

    fun onDisconnected() {
        _uiState.value = MainUiState.Idle
    }

    fun onPermissionDenied() {
        _uiState.value = MainUiState.PermissionDenied
    }

    fun resetState() {
        _uiState.value = MainUiState.Idle
    }

    fun getConferenceOptions(config: CallConfig): JitsiMeetConferenceOptions {
        return getJitsiOptionsUseCase(
            roomName = config.roomId,
            displayName = config.displayName,
            audioMuted = config.isAudioMuted,
            videoMuted = config.isVideoMuted,
            serverUrl = config.serverUrl
        )
    }

    fun getJitsiDefaultOptions(): JitsiMeetConferenceOptions {
        return getJitsiOptionsUseCase.getDefaultOptions(customServerUrl)
    }
}

