package com.klip.app

import android.Manifest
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
import com.klip.app.feature.clipboard.ui.copySetupContent
import com.klip.app.feature.clipboard.ui.historyContent
import com.klip.app.feature.pairing.ui.PairingRoute
import com.klip.app.ui.theme.KlipTheme

class MainActivity : ComponentActivity() {
    private val permissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onStart() {
        super.onStart()
        // Android only allows this while the app is visible.
        ConnectionService.start(this, fromUi = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            // For new screenshots and the connection status. Granted ones show nothing.
            permissions.launch(
                if (Build.VERSION.SDK_INT >= 33) {
                    arrayOf(
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                } else {
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                },
            )
        }
        setContent {
            KlipTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // The app level joins the two features; they do not know each other.
                    val setup = copySetupContent()
                    val history = historyContent()
                    PairingRoute(
                        pairedContent = {
                            setup()
                            history()
                        },
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}