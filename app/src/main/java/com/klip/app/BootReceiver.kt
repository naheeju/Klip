package com.klip.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.klip.app.feature.pairing.domain.usecase.ObservePairedLaptop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Brings the connection back after a reboot or an app update. Android delivers
 * the boot broadcast only after the first unlock.
 */
class BootReceiver : BroadcastReceiver(), KoinComponent {

    private val scope: CoroutineScope by inject()
    private val observePairedLaptop: ObservePairedLaptop by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pending = goAsync()
        scope.launch {
            try {
                if (observePairedLaptop().first() != null) {
                    ConnectionService.start(context, fromUi = false)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
