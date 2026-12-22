package com.klip.app.feature.clipboard.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.klip.app.R
import com.klip.app.feature.clipboard.domain.usecase.ObserveCopies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Keeps the app process, and so the connection, alive while other apps are in
 * front. It holds no logic of its own.
 */
class ConnectionService : Service() {

    private val observeCopies: ObserveCopies by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var copyJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW
            ),
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(getString(R.string.sync_notification))
            .build()
        ServiceCompat.startForeground(
            this, 1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        // Once per service: each new log reader asks the user for consent again.
        if (copyJob == null) {
            copyJob = scope.launch {
                observeCopies().collect {
                    startActivity(
                        Intent(this@ConnectionService, ClipboardReaderActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        return START_STICKY
    }

    private companion object {
        const val CHANNEL = "connection"
    }
}
