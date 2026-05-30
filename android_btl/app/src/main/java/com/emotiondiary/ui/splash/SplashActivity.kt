package com.emotiondiary.ui.splash

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.emotiondiary.R
import com.emotiondiary.ui.home.HomeActivity

/**
 * SplashActivity — branded entry point of the application.
 * Waits 1500ms (fixed delay) then navigates to HomeActivity and finishes itself.
 * No back-navigation to Splash is possible (D-01 through D-04).
 */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }, 1500L)
    }
}
