package com.secoms.meetus.presentation.call

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.materialswitch.MaterialSwitch
import com.secoms.meetus.R
import com.secoms.meetus.databinding.ActivityMainBinding
import org.jitsi.meet.sdk.BroadcastEvent
import org.jitsi.meet.sdk.JitsiMeet
import org.jitsi.meet.sdk.JitsiMeetView
import org.jitsi.meet.sdk.JitsiMeetActivity
import kotlinx.coroutines.launch

class MainActivity : JitsiMeetActivity() {

    private lateinit var binding: ActivityMainBinding
    private var jitsiMeetView: JitsiMeetView? = null
    private var pendingCallConfig: CallConfig? = null
    private var activeTab: DashboardTab = DashboardTab.MEET_CHAT

    // Manual VM Initialization (Clean Architecture integration)
    private val viewModel: MainViewModel by lazy {
        val repository = com.secoms.meetus.data.repository.CallRepositoryImpl()
        val useCase = com.secoms.meetus.domain.usecase.GetJitsiOptionsUseCase(repository)
        MainViewModel(useCase)
    }

    // Auto-hide controls overlay variables
    private val handler = Handler(Looper.getMainLooper())
    private val hideControlsRunnable = Runnable { hideControls() }

    // Utility dimensions
    private val dp100 by lazy { dpToPx(100) }

    // Register permissions launcher
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: false
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false

        if (cameraGranted && audioGranted) {
            hidePermissionPanel()
            pendingCallConfig?.let { config ->
                viewModel.startMeeting(
                    roomId = config.roomId,
                    displayName = config.displayName,
                    isAudioMuted = config.isAudioMuted,
                    isVideoMuted = config.isVideoMuted
                )
            }
        } else {
            viewModel.onPermissionDenied()
        }
    }

    private val jitsiBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                val event = BroadcastEvent(it)
                when (event.type) {
                    BroadcastEvent.Type.CONFERENCE_TERMINATED -> {
                        runOnUiThread {
                            viewModel.onDisconnected()
                        }
                    }
                    BroadcastEvent.Type.CONFERENCE_JOINED -> {
                        runOnUiThread {
                            val activeRoom = pendingCallConfig?.roomId ?: "Zoom Room"
                            viewModel.onConnected(activeRoom)
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Make window status bar translucent and draw behind it
        window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE 
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )

        // Initialize Jitsi Meet Default Settings
        try {
            JitsiMeet.setDefaultConferenceOptions(viewModel.getJitsiDefaultOptions())
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Initialize UI animations & setup listeners
        startPulseAnimation(binding.statusDot)
        setupListeners()
        observeViewModelState()
        runStaggeredEntranceAnimation()
    }


    private fun setupListeners() {
        // --- 1. TAB 1: MEET & CHAT ACTIONS (MOCKUP MATCH) ---
        binding.btnHeroStartMeeting.setOnClickListener {
            animateShrinkClick(it) {
                showNewMeetingBottomSheet()
            }
        }

        binding.btnActionJoin.setOnClickListener {
            animateShrinkClick(it) {
                showJoinMeetingBottomSheet()
            }
        }

        binding.btnActionSchedule.setOnClickListener {
            animateShrinkClick(it) {
                showScheduleBottomSheet()
            }
        }

        // --- 2. PERSONAL MEETING ID (PMI) CARD ---
        binding.btnStartPmi.setOnClickListener {
            animateHeroCardPop(binding.pmiCard)
            animateShrinkClick(it) {
                val config = CallConfig(
                    roomId = "PMI-" + viewModel.personalMeetingId.replace("-", ""),
                    displayName = viewModel.userDisplayName
                )
                checkPermissionsAndStartConfig(config)
            }
        }

        binding.btnCopyPmi.setOnClickListener {
            animateShrinkClick(it) {
                val inviteUrl = "${viewModel.customServerUrl}/PMI-${viewModel.personalMeetingId.replace("-", "")}"
                copyToClipboard("Personal Meeting Link", inviteUrl)
            }
        }

        // --- 3. RECENT MEETINGS ---
        binding.btnRejoin1.setOnClickListener {
            animateShrinkClick(it) {
                val config = CallConfig(
                    roomId = "MeetUs-TeamStandup",
                    displayName = viewModel.userDisplayName
                )
                checkPermissionsAndStartConfig(config)
            }
        }

        binding.btnRejoin2.setOnClickListener {
            animateShrinkClick(it) {
                val config = CallConfig(
                    roomId = "MeetUs-TechSync",
                    displayName = viewModel.userDisplayName
                )
                checkPermissionsAndStartConfig(config)
            }
        }

        // --- 4. BOTTOM NAVIGATION BAR TABS ---
        binding.btnNavMeet.setOnClickListener {
            animateShrinkClick(it) {
                viewModel.selectTab(DashboardTab.MEET_CHAT)
            }
        }

        binding.btnNavMeetings.setOnClickListener {
            animateShrinkClick(it) {
                viewModel.selectTab(DashboardTab.MEETINGS)
            }
        }

        binding.btnNavSettings.setOnClickListener {
            animateShrinkClick(it) {
                viewModel.selectTab(DashboardTab.SETTINGS)
            }
        }

        // --- 5. SETTINGS SCREEN ACTIONS ---
        binding.btnSaveSettings.setOnClickListener {
            animateShrinkClick(it) {
                val name = binding.etSettingsDisplayName.text.toString().trim()
                val server = binding.etSettingsServerUrl.text.toString().trim()
                viewModel.saveSettings(name, server)

                binding.tvHeaderUserName.text = "Hi, ${viewModel.userDisplayName} 👋"
                binding.tvAvatarInitial.text = if (viewModel.userDisplayName.isNotEmpty()) {
                    viewModel.userDisplayName.substring(0, 1).uppercase()
                } else "U"

                Toast.makeText(this, getString(R.string.settings_saved_toast), Toast.LENGTH_SHORT).show()
            }
        }

        // --- 6. PERMISSION PANEL ACTIONS ---
        binding.btnGrantPermission.setOnClickListener {
            animateShrinkClick(it) {
                requestPermissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            }
        }

        binding.btnOpenSettings.setOnClickListener {
            animateShrinkClick(it) {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
        }

        // --- 7. CUSTOM IN-CALL CONTROL ACTIONS ---
        binding.btnMuteAudio.setOnClickListener {
            animateShrinkClick(it) {
                isMicMuted = !isMicMuted
                val muteIntent = Intent("org.jitsi.meet.SET_AUDIO_MUTED").apply {
                    putExtra("muted", isMicMuted)
                }
                androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this).sendBroadcast(muteIntent)
                
                binding.btnMuteAudio.setBackgroundResource(if (isMicMuted) R.drawable.bg_end_call_button else R.drawable.bg_control_button)
                binding.btnMuteAudio.setImageResource(if (isMicMuted) R.drawable.ic_mic_off else R.drawable.ic_mic)
                Toast.makeText(this, if (isMicMuted) "Microphone Muted" else "Microphone Unmuted", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnMuteVideo.setOnClickListener {
            animateShrinkClick(it) {
                isCamMuted = !isCamMuted
                val videoIntent = Intent("org.jitsi.meet.SET_VIDEO_MUTED").apply {
                    putExtra("muted", isCamMuted)
                }
                androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this).sendBroadcast(videoIntent)
                
                binding.btnMuteVideo.setBackgroundResource(if (isCamMuted) R.drawable.bg_end_call_button else R.drawable.bg_control_button)
                binding.btnMuteVideo.setImageResource(if (isCamMuted) R.drawable.ic_videocam_off else R.drawable.ic_videocam)
                Toast.makeText(this, if (isCamMuted) "Camera Turned Off" else "Camera Turned On", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnSwitchCamera.setOnClickListener {
            animateShrinkClick(it) {
                val switchIntent = Intent("org.jitsi.meet.TOGGLE_CAMERA")
                androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this).sendBroadcast(switchIntent)
                Toast.makeText(this, "Switching Camera...", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnEndCall.setOnClickListener {
            animateShrinkClick(it) {
                viewModel.resetState()
            }
        }
    }

    // Dynamic Light / Dark Mode System with High Contrast & Mockup Styling
    private fun applyThemeUI(isDarkMode: Boolean) {
        val primaryTextColor = getColor(if (isDarkMode) R.color.white else R.color.light_text_primary)
        val secondaryTextColor = getColor(if (isDarkMode) R.color.text_secondary else R.color.light_text_secondary)
        val cardBgRes = if (isDarkMode) R.drawable.bg_flutter_card_dark else R.drawable.bg_flutter_card_light

        binding.switchSettingsDarkMode.isChecked = isDarkMode

        if (isDarkMode) {
            binding.rootLayout.setBackgroundResource(R.drawable.bg_main_gradient)
            binding.bottomNavigationBar.setBackgroundResource(R.drawable.bg_full_bottom_nav_dark)
            binding.navActiveIndicatorPill.setBackgroundResource(R.drawable.bg_nav_active_pill_dark)
        } else {
            binding.rootLayout.setBackgroundResource(R.drawable.bg_light_gradient)
            binding.bottomNavigationBar.setBackgroundResource(R.drawable.bg_full_bottom_nav_light)
            binding.navActiveIndicatorPill.setBackgroundResource(R.drawable.bg_nav_active_pill_light)
        }

        // Apply Greeting Header Text
        binding.tvHeaderUserName.text = "Hi, ${if (viewModel.userDisplayName.isNotEmpty()) viewModel.userDisplayName else "Livia"} 👋"
        binding.tvHeaderUserName.setTextColor(primaryTextColor)
        binding.tvStatus.setTextColor(secondaryTextColor)

        // Tab 1 Page (Meet & Chat Mockup)
        binding.cardHeroConference.setBackgroundResource(if (isDarkMode) R.drawable.bg_hero_conference_card else R.drawable.bg_flutter_card_light)
        binding.tvHeroTitle.setTextColor(primaryTextColor)
        binding.tvHeroSubtitle.setTextColor(secondaryTextColor)

        // Tab 2 Page (Meetings & History)
        binding.tvTitleTabMeetings.setTextColor(primaryTextColor)
        binding.pmiCard.setBackgroundResource(cardBgRes)
        binding.tvPmiLabel.setTextColor(secondaryTextColor)
        binding.tvPmiNumber.setTextColor(primaryTextColor)
        binding.btnCopyPmi.setBackgroundResource(cardBgRes)
        binding.btnCopyPmi.setTextColor(secondaryTextColor)
        binding.tvHistoryLabel.setTextColor(primaryTextColor)

        binding.itemRecent1.setBackgroundResource(cardBgRes)
        binding.tvRecentName1.setTextColor(primaryTextColor)
        binding.tvRecentId1.setTextColor(secondaryTextColor)

        binding.itemRecent2.setBackgroundResource(cardBgRes)
        binding.tvRecentName2.setTextColor(primaryTextColor)
        binding.tvRecentId2.setTextColor(secondaryTextColor)

        // Tab 3 Page (Settings)
        binding.tvTitleTabSettings.setTextColor(primaryTextColor)
        binding.cardSettingsTheme.setBackgroundResource(cardBgRes)
        binding.tvThemeCardTitle.setTextColor(primaryTextColor)
        binding.tvThemeCardSub.setTextColor(secondaryTextColor)

        binding.cardSettingsProfile.setBackgroundResource(cardBgRes)
        binding.tvProfileCardTitle.setTextColor(secondaryTextColor)
        binding.tvServerCardTitle.setTextColor(secondaryTextColor)
        binding.etSettingsDisplayName.setTextColor(primaryTextColor)
        binding.etSettingsServerUrl.setTextColor(primaryTextColor)

        updateTabNavigationUI(activeTab)
    }

    // ================================================================= -->
    // BOTTOM SHEET DIALOGS (ZOOM FLOW)                                  -->
    // ================================================================= -->

    private fun showJoinMeetingBottomSheet(prefilledRoomId: String = "") {
        val dialog = BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
        val sheetView = layoutInflater.inflate(R.layout.dialog_join_meeting, null)
        
        // Theme-aware sheet background
        if (!viewModel.isDarkMode.value) {
            sheetView.setBackgroundResource(R.drawable.bg_light_bottom_sheet)
            sheetView.findViewById<TextView>(R.id.et_dialog_meeting_id)?.setTextColor(getColor(R.color.light_text_primary))
        }
        
        dialog.setContentView(sheetView)

        val etMeetingId = sheetView.findViewById<EditText>(R.id.et_dialog_meeting_id)
        val etDisplayName = sheetView.findViewById<EditText>(R.id.et_dialog_display_name)
        val switchAudio = sheetView.findViewById<MaterialSwitch>(R.id.switch_dont_connect_audio)
        val switchVideo = sheetView.findViewById<MaterialSwitch>(R.id.switch_turn_off_video)
        val btnCancel = sheetView.findViewById<Button>(R.id.btn_dialog_cancel)
        val btnJoin = sheetView.findViewById<Button>(R.id.btn_dialog_confirm_join)

        if (prefilledRoomId.isNotEmpty()) {
            etMeetingId.setText(prefilledRoomId)
        }
        etDisplayName.setText(viewModel.userDisplayName)

        btnCancel.setOnClickListener {
            animateShrinkClick(it) { dialog.dismiss() }
        }

        btnJoin.setOnClickListener {
            animateShrinkClick(it) {
                val roomId = etMeetingId.text.toString().trim()
                val displayName = etDisplayName.text.toString().trim()

                if (roomId.isEmpty()) {
                    etMeetingId.error = getString(R.string.invalid_room_id)
                    return@animateShrinkClick
                }

                dialog.dismiss()

                val config = CallConfig(
                    roomId = roomId,
                    displayName = if (displayName.isNotEmpty()) displayName else viewModel.userDisplayName,
                    isAudioMuted = switchAudio.isChecked,
                    isVideoMuted = switchVideo.isChecked
                )

                checkPermissionsAndStartConfig(config)
            }
        }

        dialog.show()
    }

    private fun showNewMeetingBottomSheet() {
        val dialog = BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
        val sheetView = layoutInflater.inflate(R.layout.dialog_new_meeting, null)
        
        if (!viewModel.isDarkMode.value) {
            sheetView.setBackgroundResource(R.drawable.bg_light_bottom_sheet)
        }

        dialog.setContentView(sheetView)

        val etDisplayName = sheetView.findViewById<EditText>(R.id.et_new_display_name)
        val switchVideoOn = sheetView.findViewById<MaterialSwitch>(R.id.switch_video_on)
        val switchUsePmi = sheetView.findViewById<MaterialSwitch>(R.id.switch_use_pmi)
        val btnCancel = sheetView.findViewById<Button>(R.id.btn_new_cancel)
        val btnStart = sheetView.findViewById<Button>(R.id.btn_new_start_confirm)

        etDisplayName.setText(viewModel.userDisplayName)

        btnCancel.setOnClickListener { animateShrinkClick(it) { dialog.dismiss() } }

        btnStart.setOnClickListener {
            animateShrinkClick(it) {
                val displayName = etDisplayName.text.toString().trim()
                val roomId = if (switchUsePmi.isChecked) {
                    "PMI-" + viewModel.personalMeetingId.replace("-", "")
                } else {
                    "MeetUs-Conf-" + java.util.UUID.randomUUID().toString().replace("-", "").take(10)
                }

                dialog.dismiss()

                val config = CallConfig(
                    roomId = roomId,
                    displayName = if (displayName.isNotEmpty()) displayName else viewModel.userDisplayName,
                    isAudioMuted = false,
                    isVideoMuted = !switchVideoOn.isChecked
                )

                checkPermissionsAndStartConfig(config)
            }
        }

        dialog.show()
    }

    private fun showScheduleBottomSheet() {
        val dialog = BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
        val sheetView = layoutInflater.inflate(R.layout.dialog_schedule, null)

        if (!viewModel.isDarkMode.value) {
            sheetView.setBackgroundResource(R.drawable.bg_light_bottom_sheet)
        }

        dialog.setContentView(sheetView)

        val etTopic = sheetView.findViewById<EditText>(R.id.et_schedule_topic)
        val btnCancel = sheetView.findViewById<Button>(R.id.btn_schedule_cancel)
        val btnConfirm = sheetView.findViewById<Button>(R.id.btn_schedule_confirm)

        btnCancel.setOnClickListener { animateShrinkClick(it) { dialog.dismiss() } }

        btnConfirm.setOnClickListener {
            animateShrinkClick(it) {
                val topic = etTopic.text.toString().trim()
                val cleanTopic = if (topic.isNotEmpty()) topic.replace(" ", "-") else "Scheduled-Meeting"
                val inviteUrl = "${viewModel.customServerUrl}/MeetUs-$cleanTopic"

                dialog.dismiss()
                copyToClipboard("Scheduled Meeting Link", inviteUrl)
            }
        }

        dialog.show()
    }

    private fun checkPermissionsAndStartConfig(config: CallConfig) {
        pendingCallConfig = config
        val hasCamera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasAudio = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        if (hasCamera && hasAudio) {
            viewModel.startMeeting(
                roomId = config.roomId,
                displayName = config.displayName,
                isAudioMuted = config.isAudioMuted,
                isVideoMuted = config.isVideoMuted
            )
        } else {
            requestPermissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, getString(R.string.link_copied_toast), Toast.LENGTH_SHORT).show()
    }

    private fun observeViewModelState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        when (state) {
                            is MainUiState.Idle -> handleIdleState()
                            is MainUiState.Connecting -> handleConnectingState(state.config)
                            is MainUiState.Connected -> handleConnectedState(state.roomName)
                            is MainUiState.PermissionDenied -> showPermissionPanel()
                            is MainUiState.Error -> {
                                Toast.makeText(this@MainActivity, state.message, Toast.LENGTH_SHORT).show()
                                viewModel.resetState()
                            }
                        }
                    }
                }

                launch {
                    viewModel.currentTab.collect { tab ->
                        updateTabNavigationUI(tab)
                    }
                }

                launch {
                    viewModel.isDarkMode.collect { isDark ->
                        applyThemeUI(isDark)
                    }
                }
            }
        }
    }



    private fun updateTabNavigationUI(newTab: DashboardTab) {
        val activeColor = ContextCompat.getColor(this, R.color.zoom_action_blue)
        val inactiveColor = if (viewModel.isDarkMode.value) {
            ContextCompat.getColor(this, R.color.text_secondary)
        } else {
            ContextCompat.getColor(this, R.color.light_text_secondary)
        }

        val oldTab = activeTab
        activeTab = newTab

        val isSlideRight = newTab.ordinal > oldTab.ordinal
        val targetView = when (newTab) {
            DashboardTab.MEET_CHAT -> binding.containerTabMeet
            DashboardTab.MEETINGS -> binding.containerTabMeetings
            DashboardTab.SETTINGS -> binding.containerTabSettings
        }
        val currentView = when (oldTab) {
            DashboardTab.MEET_CHAT -> binding.containerTabMeet
            DashboardTab.MEETINGS -> binding.containerTabMeetings
            DashboardTab.SETTINGS -> binding.containerTabSettings
        }

        if (targetView != currentView) {
            animateTabSlide(targetView, currentView, isSlideRight)
        }

        // Animate Sliding Active Pill Indicator
        binding.bottomNavigationBar.post {
            val totalWidth = binding.bottomNavigationBar.width - dpToPx(12)
            if (totalWidth > 0) {
                val tabWidth = totalWidth / 3
                val params = binding.navActiveIndicatorPill.layoutParams
                if (params.width != tabWidth) {
                    params.width = tabWidth
                    binding.navActiveIndicatorPill.layoutParams = params
                }

                val tabIndex = when (newTab) {
                    DashboardTab.MEET_CHAT -> 0
                    DashboardTab.MEETINGS -> 1
                    DashboardTab.SETTINGS -> 2
                }
                val targetX = (tabIndex * tabWidth).toFloat()

                binding.navActiveIndicatorPill.animate()
                    .translationX(targetX)
                    .setDuration(300)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .withLayer()
                    .start()
            }
        }

        // Animate icon colors and scale pops
        val meetScale = if (newTab == DashboardTab.MEET_CHAT) 1.15f else 1.0f
        val meetingsScale = if (newTab == DashboardTab.MEETINGS) 1.15f else 1.0f
        val settingsScale = if (newTab == DashboardTab.SETTINGS) 1.15f else 1.0f

        binding.ivNavMeet.animate().scaleX(meetScale).scaleY(meetScale).setDuration(200).withLayer().start()
        binding.ivNavMeetings.animate().scaleX(meetingsScale).scaleY(meetingsScale).setDuration(200).withLayer().start()
        binding.ivNavSettings.animate().scaleX(settingsScale).scaleY(settingsScale).setDuration(200).withLayer().start()

        binding.ivNavMeet.imageTintList = ColorStateList.valueOf(if (newTab == DashboardTab.MEET_CHAT) activeColor else inactiveColor)
        binding.tvNavMeet.setTextColor(if (newTab == DashboardTab.MEET_CHAT) activeColor else inactiveColor)

        binding.ivNavMeetings.imageTintList = ColorStateList.valueOf(if (newTab == DashboardTab.MEETINGS) activeColor else inactiveColor)
        binding.tvNavMeetings.setTextColor(if (newTab == DashboardTab.MEETINGS) activeColor else inactiveColor)

        binding.ivNavSettings.imageTintList = ColorStateList.valueOf(if (newTab == DashboardTab.SETTINGS) activeColor else inactiveColor)
        binding.tvNavSettings.setTextColor(if (newTab == DashboardTab.SETTINGS) activeColor else inactiveColor)
    }



    private fun animateTabSlide(targetView: View, currentView: View, slideRight: Boolean) {
        val startX = if (slideRight) 150f else -150f

        targetView.visibility = View.VISIBLE
        targetView.translationX = startX
        targetView.alpha = 0f

        targetView.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .withLayer()
            .start()

        currentView.animate()
            .translationX(if (slideRight) -150f else 150f)
            .alpha(0f)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .withLayer()
            .withEndAction {
                currentView.visibility = View.GONE
                currentView.translationX = 0f
                currentView.alpha = 1f
            }
            .start()
    }

    // Custom In-Call Control States & Duration Timer
    private var isMicMuted = false
    private var isCamMuted = false
    private var callSeconds = 0
    private val timerHandler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    private fun startCallTimer() {
        callSeconds = 0
        binding.tvCallTimer.visibility = View.VISIBLE
        binding.tvCallTimer.text = "00:00"
        
        timerRunnable?.let { timerHandler.removeCallbacks(it) }
        timerRunnable = object : Runnable {
            override fun run() {
                callSeconds++
                val minutes = callSeconds / 60
                val seconds = callSeconds % 60
                binding.tvCallTimer.text = String.format("%02d:%02d", minutes, seconds)
                timerHandler.postDelayed(this, 1000)
            }
        }
        timerHandler.postDelayed(timerRunnable!!, 1000)
    }

    private fun stopCallTimer() {
        timerRunnable?.let { timerHandler.removeCallbacks(it) }
        timerRunnable = null
        binding.tvCallTimer.visibility = View.GONE
        callSeconds = 0
    }

    private fun handleIdleState() {
        stopCallTimer()

        // Send hang-up broadcast to clean up Jitsi conference
        val hangUpIntent = Intent("org.jitsi.meet.HANG_UP")
        androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this).sendBroadcast(hangUpIntent)
        
        binding.remoteVideoContainer.removeAllViews()
        unregisterJitsiReceiver()
        jitsiMeetView = null
        
        binding.remoteVideoContainer.addView(binding.waitingOverlay)
        binding.waitingOverlay.visibility = View.VISIBLE
        binding.waitingOverlay.alpha = 1f

        binding.controlsPanel.visibility = View.GONE
        binding.localPreviewCard.visibility = View.GONE

        handler.removeCallbacks(hideControlsRunnable)

        showStatus(getString(R.string.status_ready_text), R.color.status_ready)
        animateCallToMainTransition()
    }

    private fun handleConnectingState(config: CallConfig) {
        animateMainToCallTransition()
        showStatus(getString(R.string.status_connecting_text), R.color.status_connecting)
        connectToJitsi(config)
    }

    private fun handleConnectedState(roomName: String) {
        updateCallStatus("Connected: $roomName", R.color.status_connected)
        binding.waitingOverlay.visibility = View.GONE
        binding.controlsPanel.visibility = View.GONE
        binding.localPreviewCard.visibility = View.GONE
    }

    private fun connectToJitsi(config: CallConfig) {
        binding.localPreviewCard.visibility = View.GONE
        binding.controlsPanel.visibility = View.GONE

        val view = JitsiMeetView(this)
        jitsiMeetView = view

        binding.remoteVideoContainer.removeAllViews()
        binding.remoteVideoContainer.addView(view)

        // Join conference with user config (display name, mute options, server url)
        view.join(viewModel.getConferenceOptions(config))

        registerJitsiReceiver()
        updateCallStatus("Connecting to ${config.roomId}...", R.color.status_connecting)
    }

    private fun registerJitsiReceiver() {
        val intentFilter = IntentFilter()
        intentFilter.addAction(BroadcastEvent.Type.CONFERENCE_JOINED.action)
        intentFilter.addAction(BroadcastEvent.Type.CONFERENCE_TERMINATED.action)
        androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this)
            .registerReceiver(jitsiBroadcastReceiver, intentFilter)
    }

    private fun unregisterJitsiReceiver() {
        try {
            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this)
                .unregisterReceiver(jitsiBroadcastReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ================================================================= -->
    // ADVANCED ANIMATIONS & UX INTERACTIVES                             -->
    // ================================================================= -->

    // 1. Elastic Shrink Touch Feedback
    private fun animateShrinkClick(view: View, onEnd: () -> Unit = {}) {
        view.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(70)
            .withLayer()
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(150)
                    .setInterpolator(OvershootInterpolator(2.5f))
                    .withLayer()
                    .withEndAction {
                        onEnd()
                    }
                    .start()
            }
            .start()
    }

    // 2. Hero Elevation Pop Animation
    private fun animateHeroCardPop(view: View) {
        view.animate()
            .scaleX(1.04f)
            .scaleY(1.04f)
            .setDuration(120)
            .withLayer()
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(200)
                    .setInterpolator(OvershootInterpolator(1.8f))
                    .withLayer()
                    .start()
            }
            .start()
    }

    private fun startPulseAnimation(view: View) {
        val pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.4f, 1.0f),
            PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.4f, 1.0f),
            PropertyValuesHolder.ofFloat("alpha", 1.0f, 0.5f, 1.0f)
        )
        pulseAnim.duration = 1500
        pulseAnim.repeatCount = ObjectAnimator.INFINITE
        pulseAnim.start()
    }

    private fun animateMainToCallTransition() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }

        binding.mainScreenPanel.animate()
            .alpha(0f)
            .scaleX(0.9f)
            .scaleY(0.9f)
            .setDuration(400)
            .withEndAction {
                binding.mainScreenPanel.visibility = View.GONE
            }
            .start()

        binding.callScreenPanel.visibility = View.VISIBLE
        binding.callScreenPanel.alpha = 0f
        binding.callScreenPanel.translationY = binding.rootLayout.height.toFloat()

        binding.callScreenPanel.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(500)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                showControls()
            }
            .start()
    }

    private fun animateCallToMainTransition() {
        binding.callScreenPanel.animate()
            .alpha(0f)
            .translationY(binding.rootLayout.height.toFloat())
            .setDuration(450)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                binding.callScreenPanel.visibility = View.GONE
                showStatus(getString(R.string.status_ready_text), R.color.status_ready)
            }
            .start()

        binding.mainScreenPanel.visibility = View.VISIBLE
        binding.mainScreenPanel.alpha = 0f
        binding.mainScreenPanel.scaleX = 0.9f
        binding.mainScreenPanel.scaleY = 0.9f
        binding.mainScreenPanel.animate()
            .alpha(1f)
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setDuration(450)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun showStatus(message: String, colorResId: Int) {
        binding.tvStatus.text = message
        binding.statusDot.backgroundTintList = ColorStateList.valueOf(getColor(colorResId))
    }

    private fun updateCallStatus(message: String, colorResId: Int) {
        binding.tvCallStatus.text = message
        binding.callStatusDot.backgroundTintList = ColorStateList.valueOf(getColor(colorResId))
    }

    private fun showControls() {
        handler.removeCallbacks(hideControlsRunnable)
        binding.controlsPanel.visibility = View.VISIBLE
        binding.controlsPanel.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(350)
            .setInterpolator(OvershootInterpolator(1.0f))
            .start()

        handler.postDelayed(hideControlsRunnable, 3000)
    }

    private fun hideControls() {
        binding.controlsPanel.animate()
            .alpha(0f)
            .translationY(binding.controlsPanel.height.toFloat() + dp100)
            .setDuration(350)
            .setInterpolator(AccelerateInterpolator())
            .start()
    }

    private fun showPermissionPanel() {
        binding.permissionPanel.visibility = View.VISIBLE
        binding.permissionPanel.alpha = 0f
        binding.permissionPanel.animate()
            .alpha(1f)
            .setDuration(300)
            .start()
    }

    private fun hidePermissionPanel() {
        binding.permissionPanel.animate()
            .alpha(0f)
            .setDuration(300)
            .withEndAction {
                binding.permissionPanel.visibility = View.GONE
            }
            .start()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun runStaggeredEntranceAnimation() {
        binding.headerBar.translationY = -60f
        binding.headerBar.alpha = 0f

        binding.quickActionsGrid.translationY = 80f
        binding.quickActionsGrid.alpha = 0f

        binding.pmiCard.translationY = 100f
        binding.pmiCard.alpha = 0f

        binding.tabContentFrame.translationY = 120f
        binding.tabContentFrame.alpha = 0f

        binding.bottomNavigationBar.translationY = 140f
        binding.bottomNavigationBar.alpha = 0f

        binding.headerBar.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(400)
            .setInterpolator(FastOutSlowInInterpolator())
            .withLayer()
            .start()

        binding.quickActionsGrid.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(450)
            .setStartDelay(100)
            .setInterpolator(OvershootInterpolator(1.2f))
            .withLayer()
            .start()

        binding.pmiCard.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(500)
            .setStartDelay(200)
            .setInterpolator(OvershootInterpolator(1.2f))
            .withLayer()
            .start()

        binding.tabContentFrame.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(550)
            .setStartDelay(280)
            .setInterpolator(FastOutSlowInInterpolator())
            .withLayer()
            .start()

        binding.bottomNavigationBar.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(600)
            .setStartDelay(350)
            .setInterpolator(OvershootInterpolator(1.3f))
            .withLayer()
            .start()
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(hideControlsRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacks(hideControlsRunnable)
        
        unregisterJitsiReceiver()
        val hangUpIntent = Intent("org.jitsi.meet.HANG_UP")
        androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this).sendBroadcast(hangUpIntent)
        jitsiMeetView?.dispose()
        jitsiMeetView = null
        
        super.onDestroy()
    }
}

