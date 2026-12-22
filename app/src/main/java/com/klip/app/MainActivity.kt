package com.klip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.klip.app.feature.pairing.ui.PairingRoute
import com.klip.app.ui.theme.KlipTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KlipTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PairingRoute(Modifier.padding(innerPadding))
                }
            }
        }
    }
}