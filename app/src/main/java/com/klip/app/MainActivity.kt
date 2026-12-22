package com.klip.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.klip.app.feature.clipboard.ui.ConnectionService
import com.klip.app.feature.clipboard.ui.historyContent
import com.klip.app.feature.pairing.ui.PairingRoute
import com.klip.app.ui.theme.KlipTheme

class MainActivity : ComponentActivity() {
    private val mediaPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onStart() {
        super.onStart()
        // Android only allows this while the app is visible.
        startForegroundService(Intent(this, ConnectionService::class.java))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            // Needed to read new screenshots. Already granted requests show nothing.
            mediaPermission.launch(
                if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
                else Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
        setContent {
            KlipTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // The app level joins the two features; they do not know each other.
                    PairingRoute(historyContent(), Modifier.padding(innerPadding))
                }
            }
        }
    }
}