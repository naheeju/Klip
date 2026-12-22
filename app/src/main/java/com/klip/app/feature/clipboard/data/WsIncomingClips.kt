package com.klip.app.feature.clipboard.data

import com.klip.app.core.transport.KlipTransport
import com.klip.app.feature.clipboard.domain.IncomingClips
import kotlinx.coroutines.flow.Flow

class WsIncomingClips(transport: KlipTransport) : IncomingClips {
    override val texts: Flow<String> = transport.texts
}
