package com.personal.musicdl

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Actividad invisible: pide permiso para capturar el audio interno (diálogo del sistema)
 * y lanza CaptureService. Si el usuario cancela, se reconoce con el micrófono.
 */
class RecognizeActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        start(r.resultCode, r.data)
    }

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) askProjection() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            perms += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            perms += Manifest.permission.POST_NOTIFICATIONS
        if (perms.isEmpty()) askProjection() else micLauncher.launch(perms.toTypedArray())
    }

    private fun askProjection() {
        // Modo micrófono directo: sin el diálogo de "compartir pantalla"
        if (intent.getBooleanExtra(EXTRA_FORCE_INTERNAL, false).not() && Prefs(this).quickMode == 1) {
            start(Activity.RESULT_CANCELED, null); return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    private fun start(code: Int, data: Intent?) {
        val i = Intent(this, CaptureService::class.java)
            .putExtra(CaptureService.EXTRA_CODE, if (data != null) code else Activity.RESULT_CANCELED)
        if (data != null) i.putExtra(CaptureService.EXTRA_DATA, data)
        ContextCompat.startForegroundService(this, i)
        finish()
    }

    companion object { const val EXTRA_FORCE_INTERNAL = "force_internal" }
}
