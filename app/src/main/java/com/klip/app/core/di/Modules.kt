package com.klip.app.core.di

import android.os.Build
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.klip.app.core.transport.KlipTransport
import com.klip.app.feature.clipboard.data.AndroidClipboard
import com.klip.app.feature.clipboard.data.AndroidCopyAccess
import com.klip.app.feature.clipboard.data.ClipboardWatch
import com.klip.app.feature.clipboard.domain.CopyAccess
import com.klip.app.feature.clipboard.ui.CopySetupViewModel
import com.klip.app.feature.pairing.data.NsdLaptopFinder
import com.klip.app.feature.pairing.data.WifiNetworkMonitor
import com.klip.app.feature.pairing.domain.LaptopFinder
import com.klip.app.feature.pairing.domain.NetworkMonitor
import com.klip.app.feature.pairing.domain.usecase.KeepConnected
import com.klip.app.feature.clipboard.data.LogcatCopyDetector
import com.klip.app.feature.clipboard.data.MediaStoreScreenshots
import com.klip.app.feature.clipboard.domain.CopyDetector
import com.klip.app.feature.clipboard.domain.usecase.ObserveCopies
import com.klip.app.feature.clipboard.domain.usecase.SendCopiedClip
import com.klip.app.feature.clipboard.data.WsClipLink
import com.klip.app.feature.clipboard.domain.ClipSender
import com.klip.app.feature.clipboard.domain.ScreenshotSource
import com.klip.app.feature.clipboard.domain.usecase.SendScreenshots
import com.klip.app.feature.clipboard.domain.IncomingClips
import com.klip.app.feature.clipboard.domain.LocalClipboard
import com.klip.app.feature.clipboard.domain.usecase.SyncIncomingClips
import com.klip.app.feature.clipboard.data.InMemoryClipHistory
import com.klip.app.feature.clipboard.domain.ClipHistory
import com.klip.app.feature.clipboard.domain.usecase.CopyAgain
import com.klip.app.feature.clipboard.domain.usecase.ObserveHistory
import com.klip.app.feature.clipboard.ui.HistoryViewModel
import com.klip.app.feature.pairing.data.KeystoreCipher
import com.klip.app.feature.pairing.data.PairingRepositoryImpl
import com.klip.app.feature.pairing.data.SecretCipher
import com.klip.app.feature.pairing.data.WsLaptopLink
import com.klip.app.feature.pairing.domain.LaptopLink
import com.klip.app.feature.pairing.domain.PairingRepository
import com.klip.app.feature.pairing.domain.usecase.ConnectToLaptop
import com.klip.app.feature.pairing.domain.usecase.ForgetLaptop
import com.klip.app.feature.pairing.domain.usecase.ObserveConnection
import com.klip.app.feature.pairing.domain.usecase.ObservePairedLaptop
import com.klip.app.feature.pairing.domain.usecase.PairWithLaptop
import com.klip.app.feature.pairing.domain.usecase.ParsePairingQr
import com.klip.app.feature.pairing.ui.PairingViewModel
import com.klip.app.feature.update.data.ApkInstaller
import com.klip.app.feature.update.data.GithubUpdateRepository
import com.klip.app.feature.update.domain.UpdateRepository
import com.klip.app.feature.update.ui.UpdateViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

/** The one place where implementations are tied to interfaces. */
val coreModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).build() }
    single { KlipTransport(get(), get()) }
}

val pairingModule = module {
    single {
        PreferenceDataStoreFactory.create { androidContext().preferencesDataStoreFile("pairing") }
    }
    single<SecretCipher> { KeystoreCipher() }
    single<PairingRepository> { PairingRepositoryImpl(get(), get()) }
    single<LaptopLink> { WsLaptopLink(get(), Build.MODEL) }

    factoryOf(::ParsePairingQr)
    factoryOf(::PairWithLaptop)
    factoryOf(::ConnectToLaptop)
    factoryOf(::ForgetLaptop)
    factoryOf(::ObserveConnection)
    factoryOf(::ObservePairedLaptop)
    single<NetworkMonitor> { WifiNetworkMonitor(androidContext()) }
    single<LaptopFinder> { NsdLaptopFinder(androidContext()) }
    factoryOf(::KeepConnected)
    viewModelOf(::PairingViewModel)
}

val clipboardModule = module {
    single { WsClipLink(get()) }
    single<IncomingClips> { get<WsClipLink>() }
    single<ClipSender> { get<WsClipLink>() }
    single<ScreenshotSource> { MediaStoreScreenshots(androidContext()) }
    factoryOf(::SendScreenshots)
    single { ClipboardWatch(androidContext()) }
    single<CopyDetector> { LogcatCopyDetector(androidContext(), get()) }
    single<CopyAccess> { AndroidCopyAccess(androidContext()) }
    factoryOf(::ObserveCopies)
    viewModelOf(::CopySetupViewModel)
    factoryOf(::SendCopiedClip)
    single<LocalClipboard> { AndroidClipboard(androidContext(), get()) }
    factoryOf(::SyncIncomingClips)
    single<ClipHistory> { InMemoryClipHistory() }
    factoryOf(::ObserveHistory)
    factoryOf(::CopyAgain)
    viewModelOf(::HistoryViewModel)
}

val updateModule = module {
    single<UpdateRepository> { GithubUpdateRepository(androidContext(), get()) }
    single { ApkInstaller(androidContext()) }
    viewModelOf(::UpdateViewModel)
}
