package com.secoms.meetus.data.repository

import com.secoms.meetus.domain.repository.CallRepository
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetUserInfo
import java.net.URL

class CallRepositoryImpl : CallRepository {

    override fun getConferenceOptions(
        roomName: String,
        displayName: String?,
        audioMuted: Boolean,
        videoMuted: Boolean,
        serverUrl: String?
    ): JitsiMeetConferenceOptions {
        val builder = JitsiMeetConferenceOptions.Builder()
            .setRoom(roomName)
            .setAudioMuted(audioMuted)
            .setVideoMuted(videoMuted)
            .setFeatureFlag("welcomepage.enabled", false)
            .setFeatureFlag("prejoinPageEnabled", false)
            .setFeatureFlag("lobby-mode.enabled", false)
            .setFeatureFlag("security-options.enabled", false)
            .setFeatureFlag("meeting-password.enabled", false)
            .setFeatureFlag("toolbox.enabled", true)
            .setFeatureFlag("chat.enabled", true)
            .setFeatureFlag("invite.enabled", true)
            .setFeatureFlag("pip.enabled", true)

        val targetUrl = if (!serverUrl.isNullOrBlank() && !serverUrl.equals("https://meet.jit.si", ignoreCase = true)) {
            if (serverUrl.startsWith("http://") || serverUrl.startsWith("https://")) serverUrl else "https://$serverUrl"
        } else {
            "https://jitsi.riot.im"
        }

        try {
            builder.setServerURL(URL(targetUrl))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (!displayName.isNullOrBlank()) {
            val userInfo = JitsiMeetUserInfo()
            userInfo.displayName = displayName
            builder.setUserInfo(userInfo)
        }

        return builder.build()
    }

    override fun getDefaultOptions(serverUrl: String?): JitsiMeetConferenceOptions {
        val url = if (!serverUrl.isNullOrBlank() && !serverUrl.equals("https://meet.jit.si", ignoreCase = true)) {
            if (serverUrl.startsWith("http://") || serverUrl.startsWith("https://")) serverUrl else "https://$serverUrl"
        } else {
            "https://jitsi.riot.im"
        }

        return JitsiMeetConferenceOptions.Builder()
            .setServerURL(URL(url))
            .setFeatureFlag("welcomepage.enabled", false)
            .setFeatureFlag("prejoinPageEnabled", false)
            .build()
    }
}


