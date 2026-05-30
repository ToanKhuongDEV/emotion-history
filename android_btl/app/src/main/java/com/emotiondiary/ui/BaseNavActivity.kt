package com.emotiondiary.ui

import android.content.Intent
import android.view.HapticFeedbackConstants
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import com.emotiondiary.R
import com.emotiondiary.ui.home.HomeActivity
import com.emotiondiary.ui.search.SearchActivity
import com.emotiondiary.ui.settings.SettingsActivity
import com.emotiondiary.ui.statistics.StatisticsActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * BaseNavActivity — shared base for all 4 bottom-nav tab screens.
 *
 * Responsibilities:
 *  1. Wire up BottomNavigationView with the correct selectedItemId for each screen.
 *  2. Apply transitionOpen(fade_in, stay) so tabs cross-fade (API 34+ safe).
 *  3. Apply FLAG_ACTIVITY_REORDER_TO_FRONT so Android reuses existing Activity instances.
 *
 * Subclasses must:
 *  - Call setupBottomNav(R.id.nav_xxx) in their onCreate() AFTER setContentView().
 *  - Have a BottomNavigationView with id=R.id.bottom_navigation in their layout.
 */
abstract class BaseNavActivity : AppCompatActivity() {

    /** The nav item ID for this screen. Stored so onResume() can re-sync the highlight. */
    private var currentNavId: Int = 0

    /**
     * Wires the BottomNavigationView found in the layout.
     * @param navId — the menu item ID for this screen (e.g. R.id.nav_home)
     */
    protected fun setupBottomNav(navId: Int) {
        currentNavId = navId
        syncTabHighlight() // also calls attachTabListener() internally
    }

    /**
     * Re-sync the selected tab highlight when this Activity is brought to front
     * via FLAG_ACTIVITY_REORDER_TO_FRONT (returning from another tab).
     * Does NOT re-attach the listener to avoid duplicate listener registration.
     */
    override fun onResume() {
        super.onResume()
        syncTabHighlight()
    }

    /**
     * Sets bottomNav.selectedItemId = currentNavId WITHOUT attaching a listener,
     * so it is safe to call from onResume() without risking an infinite loop.
     */
    private fun syncTabHighlight() {
        if (currentNavId == 0) return
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation) ?: return
        // Temporarily clear listener before setting selectedItemId to prevent
        // the listener from firing and launching a new Activity for the same tab.
        bottomNav.setOnItemSelectedListener(null)
        bottomNav.selectedItemId = currentNavId
        // Re-attach the navigation listener
        attachTabListener()
    }

    /** Attaches the item-selected listener that handles cross-tab navigation. */
    private fun attachTabListener() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation) ?: return
        bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId == currentNavId) return@setOnItemSelectedListener true
            val intent = when (item.itemId) {
                R.id.nav_home       -> Intent(this, HomeActivity::class.java)
                R.id.nav_search     -> Intent(this, SearchActivity::class.java)
                R.id.nav_statistics -> Intent(this, StatisticsActivity::class.java)
                R.id.nav_settings   -> Intent(this, SettingsActivity::class.java)
                else                -> null
            } ?: return@setOnItemSelectedListener false

            // Haptic tap feedback on every successful tab switch
            bottomNav.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)

            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            startActivity(intent)
            // Cross-fade: new screen fades in, current fades out simultaneously
            transitionOpen(R.anim.fade_in, R.anim.slide_fade_exit)
            true
        }
    }

    /**
     * API-safe forward transition helper.
     * Uses overrideActivityTransition() on API 34+, falls back to overridePendingTransition().
     */
    protected fun transitionOpen(enterAnim: Int, exitAnim: Int) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, enterAnim, exitAnim)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(enterAnim, exitAnim)
        }
    }

    /**
     * API-safe back/close transition helper.
     */
    protected fun transitionClose(enterAnim: Int, exitAnim: Int) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(enterAnim, exitAnim)
        }
    }

    /**
     * Slide-up + fade-in entrance animation for content sections.
     * Loads a fresh Animation instance per view so multiple views can animate
     * in parallel without the single-instance conflict.
     */
    protected fun animateEntrance(vararg viewIds: Int) {
        viewIds.forEach { id ->
            val view = findViewById<android.view.View>(id) ?: return@forEach
            val anim = AnimationUtils.loadAnimation(this, R.anim.slide_up_fade_in)
            view.startAnimation(anim)
        }
    }
}
