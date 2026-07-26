package com.secoms.meetus.domain.usecase

import com.secoms.meetus.domain.repository.CallRepository
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions

class GetJitsiOptionsUseCase(private val repository: CallRepository) {
    operator fun invoke(
        roomName: String,
        displayName: String? = null,
        audioMuted: Boolean = false,
        videoMuted: Boolean = false,
        serverUrl: String? = null
    ): JitsiMeetConferenceOptions {
        return repository.getConferenceOptions(
            roomName = roomName,
            displayName = displayName,
            audioMuted = audioMuted,
            videoMuted = videoMuted,
            serverUrl = serverUrl
        )
    }

    fun getDefaultOptions(serverUrl: String? = null): JitsiMeetConferenceOptions {
        return repository.getDefaultOptions(serverUrl)
    }
}

