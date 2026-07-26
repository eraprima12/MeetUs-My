package com.secoms.meetus.presentation.splash

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.secoms.meetus.R
import com.secoms.meetus.databinding.ActivitySplashBinding
import com.secoms.meetus.presentation.call.MainActivity

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Make window status bar transparent and draw behind it
        window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE 
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        )

        // Setup spring-scaling logo animation initial state
        binding.ivSplashLogo.scaleX = 0f
        binding.ivSplashLogo.scaleY = 0f
        binding.ivSplashLogo.alpha = 0f

        binding.tvSplashTitle.translationY = 50f
        binding.tvSplashTitle.alpha = 0f
        
        binding.tvSplashSubtitle.translationY = 50f
        binding.tvSplashSubtitle.alpha = 0f

        // Build spring animation for logo scaling
        val scaleX = ObjectAnimator.ofFloat(binding.ivSplashLogo, "scaleX", 0f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.ivSplashLogo, "scaleY", 0f, 1f)
        val alphaLogo = ObjectAnimator.ofFloat(binding.ivSplashLogo, "alpha", 0f, 1f)
        
        val logoAnim = AnimatorSet().apply {
            playTogether(scaleX, scaleY, alphaLogo)
            duration = 1000
            interpolator = OvershootInterpolator(1.3f)
        }

        // Fade in title
        val titleY = ObjectAnimator.ofFloat(binding.tvSplashTitle, "translationY", 50f, 0f)
        val titleAlpha = ObjectAnimator.ofFloat(binding.tvSplashTitle, "alpha", 0f, 1f)
        val titleAnim = AnimatorSet().apply {
            playTogether(titleY, titleAlpha)
            duration = 600
        }

        // Fade in subtitle
        val subtitleY = ObjectAnimator.ofFloat(binding.tvSplashSubtitle, "translationY", 50f, 0f)
        val subtitleAlpha = ObjectAnimator.ofFloat(binding.tvSplashSubtitle, "alpha", 0f, 1f)
        val subtitleAnim = AnimatorSet().apply {
            playTogether(subtitleY, subtitleAlpha)
            duration = 600
        }

        // Sequentially execute logo, title, and subtitle animations
        AnimatorSet().apply {
            playSequentially(logoAnim, titleAnim, subtitleAnim)
            start()
        }

        // Navigate to MainActivity with custom hero zoom transition
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            overridePendingTransition(R.anim.main_zoom_in_enter, R.anim.splash_zoom_out_exit)
            finish()
        }, 2600)
    }
}

