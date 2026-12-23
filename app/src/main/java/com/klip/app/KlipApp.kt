package com.klip.app

import android.app.Application
import com.klip.app.core.di.clipboardModule
import com.klip.app.core.di.coreModule
import com.klip.app.core.di.pairingModule
import com.klip.app.core.di.updateModule
import com.klip.app.feature.clipboard.domain.usecase.SendScreenshots
import com.klip.app.feature.clipboard.domain.usecase.SyncIncomingClips
import com.klip.app.feature.pairing.domain.usecase.ConnectToLaptop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class KlipApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val koin = startKoin {
            androidContext(this@KlipApp)
            modules(coreModule, pairingModule, clipboardModule, updateModule)
        }.koin

        koin.get<CoroutineScope>().launch { koin.get<SyncIncomingClips>()() }

        koin.get<CoroutineScope>().launch { koin.get<SendScreenshots>()() }

        // Reconnect to the saved laptop whenever the app process starts.
        // ConnectionService keeps it that way.
        koin.get<CoroutineScope>().launch { koin.get<ConnectToLaptop>()() }
    }
}