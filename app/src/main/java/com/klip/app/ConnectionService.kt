package com.klip.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import com.klip.app.feature.clipboard.domain.usecase.ObserveCopies
import com.klip.app.feature.clipboard.ui.ClipboardReaderActivity
import com.klip.app.feature.pairing.domain.ReconnectAnnouncer
import com.klip.app.feature.pairing.domain.model.LinkFailure
import com.klip.app.feature.pairing.domain.model.LinkStatus
import com.klip.app.feature.pairing.domain.usecase.KeepConnected
import com.klip.app.feature.pairing.domain.usecase.ObserveConnection
import com.klip.app.feature.pairing.domain.usecase.ObservePairedLaptop
import org.koin.android.ext.android.inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps the app process, and so the connection, alive while other apps are in
 * front, and mirrors the connection in notifications. It lives at app level
 * because it joins the two features.
 */
class ConnectionService : Service() {

    private val observeCopies: ObserveCopies by inject()
    private val observeConnection: ObserveConnection by inject()
    private val observePairedLaptop: ObservePairedLaptop by inject()
    private val keepConnected: KeepConnected by inject()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val appSeen = MutableStateFlow(false)
    private var started = false

    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        ServiceCompat.startForeground(
            this,
            ONGOING_ID,
            ongoing(getString(R.string.sync_notification)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        if (intent?.getBooleanExtra(EXTRA_FROM_UI, false) == true) appSeen.value = true
        // Once per service: each new log reader may ask the user for consent again.
        if (!started) {
            started = true
            scope.launch { keepConnected() }
            scope.launch { mirrorConnection() }
            scope.launch {
                observeCopies(appSeen).collect {
                    startActivity(
                        Intent(this@ConnectionService, ClipboardReaderActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        return START_STICKY
    }

    private suspend fun mirrorConnection() {
        val announcer = ReconnectAnnouncer()
        var shown: String? = null
        combine(observeConnection(), observePairedLaptop()) { link, laptop -> link to laptop?.name }
            .collect { (link, name) ->
                if (name == null) {
                    val text = getString(R.string.status_unpaired)
                    if (text != shown) notifications.notify(ONGOING_ID, ongoing(text))
                    shown = text
                    return@collect
                }
                val text = describe(link, name)
                // Retries alternate between two states with the same text.
                if (text != shown) notifications.notify(ONGOING_ID, ongoing(text))
                shown = text

                val connected = link == LinkStatus.Connected
                if (announcer.onStatus(connected, SystemClock.elapsedRealtime())) {
                    notifications.notify(ALERT_ID, alert(getString(R.string.status_connected, name)))
                } else if (!connected) {
                    notifications.cancel(ALERT_ID)
                }
            }
    }

    private fun describe(link: LinkStatus, name: String): String = when (link) {
        LinkStatus.Connected -> getString(R.string.status_connected, name)
        LinkStatus.Idle, LinkStatus.Connecting -> getString(R.string.status_searching, name)
        is LinkStatus.Failed -> when (link.reason) {
            LinkFailure.Unreachable -> getString(R.string.status_searching, name)
            LinkFailure.Unauthorized -> getString(R.string.link_unauthorized)
            LinkFailure.FingerprintMismatch -> getString(R.string.link_fingerprint)
            LinkFailure.Replaced -> getString(R.string.link_replaced)
            LinkFailure.Protocol -> getString(R.string.link_protocol)
        }
    }

    private fun createChannels() {
        notifications.createNotificationChannel(
            NotificationChannel(
                STATUS_CHANNEL,
                getString(R.string.channel_status),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        notifications.createNotificationChannel(
            NotificationChannel(
                ALERT_CHANNEL,
                getString(R.string.channel_alert),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    private fun builder(channel: String, title: String) = Notification.Builder(this, channel)
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setContentTitle(title)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    private fun ongoing(title: String) = builder(STATUS_CHANNEL, title).setOngoing(true).build()

    private fun alert(title: String) = builder(ALERT_CHANNEL, title)
        .setAutoCancel(true)
        .setTimeoutAfter(ALERT_TIMEOUT_MS)
        .build()

    companion object {
        private const val EXTRA_FROM_UI = "from_ui"
        private const val STATUS_CHANNEL = "connection"
        private const val ALERT_CHANNEL = "reconnect"
        private const val ONGOING_ID = 1
        private const val ALERT_ID = 2
        private const val ALERT_TIMEOUT_MS = 8_000L

        /** [fromUi] says the app is in front right now. */
        fun start(context: Context, fromUi: Boolean) {
            context.startForegroundService(
                Intent(context, ConnectionService::class.java).putExtra(EXTRA_FROM_UI, fromUi),
            )
        }
    }
}
