package com.secoms.meetus.domain.repository

import org.jitsi.meet.sdk.JitsiMeetConferenceOptions

interface CallRepository {
    fun getConferenceOptions(
        roomName: String,
        displayName: String? = null,
        audioMuted: Boolean = false,
        videoMuted: Boolean = false,
        serverUrl: String? = null
    ): JitsiMeetConferenceOptions
    fun getDefaultOptions(serverUrl: String? = null): JitsiMeetConferenceOptions
}

