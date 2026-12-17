package com.personal.musicdl

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.personal.musicdl.ui.AppRoot
import com.personal.musicdl.ui.MusicTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val inPip = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        handleShare(intent)
        setContent {
            val dark = when (vm.themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MusicTheme(dark) { AppRoot(vm, inPip.value) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Al salir con un vídeo reproduciéndose, pasa a ventana flotante
        if (vm.videoOpen != null && vm.video.player.isPlaying) {
            runCatching {
                enterPictureInPictureMode(
                    android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(16, 9)).build()
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip.value = isInPictureInPictureMode
    }

    private fun handleShare(intent: Intent?) {
        intent?.getStringExtra(EXTRA_SEARCH)?.let { q ->
            intent.removeExtra(EXTRA_SEARCH)
            vm.openTabRequest = 5
            vm.search(q)
            return
        }
        if (intent?.action == Intent.ACTION_SEND) {
            vm.openTabRequest = 5
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let(vm::onSharedText)
        }
    }

    companion object {
        const val EXTRA_SEARCH = "search"
    }
}
