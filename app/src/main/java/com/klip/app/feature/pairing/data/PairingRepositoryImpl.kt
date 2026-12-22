package com.klip.app.feature.pairing.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.klip.app.feature.pairing.domain.PairingRepository
import com.klip.app.feature.pairing.domain.model.PairedLaptop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID

class PairingRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) : PairingRepository {

    override fun observeLaptop(): Flow<PairedLaptop?> =
        dataStore.data.map(::toLaptop).flowOn(Dispatchers.IO)

    override suspend fun currentLaptop(): PairedLaptop? = observeLaptop().first()

    override suspend fun deviceId(): String {
        val prefs = dataStore.edit {
            if (it[DEVICE_ID] == null) it[DEVICE_ID] = UUID.randomUUID().toString()
        }
        return checkNotNull(prefs[DEVICE_ID])
    }

    override suspend fun save(laptop: PairedLaptop) {
        val sealedSecret = cipher.encrypt(laptop.secret)
        dataStore.edit {
            it[NAME] = laptop.name
            it[HOST] = laptop.host
            it[PORT] = laptop.port
            it[FINGERPRINT] = laptop.fingerprint
            it[SECRET] = sealedSecret
            it[DEVICE_ID] = laptop.deviceId
        }
    }

    override suspend fun clear() {
        dataStore.edit {
            it.remove(NAME)
            it.remove(HOST)
            it.remove(PORT)
            it.remove(FINGERPRINT)
            it.remove(SECRET)
        }
    }

    /** A record that is incomplete, or whose secret cannot be decrypted, counts as "not paired". */
    private fun toLaptop(p: Preferences): PairedLaptop? {
        val secret = p[SECRET]?.let(cipher::decrypt) ?: return null
        return PairedLaptop(
            name = p[NAME] ?: return null,
            host = p[HOST] ?: return null,
            port = p[PORT] ?: return null,
            fingerprint = p[FINGERPRINT] ?: return null,
            deviceId = p[DEVICE_ID] ?: return null,
            secret = secret,
        )
    }

    private companion object {
        val NAME = stringPreferencesKey("laptop_name")
        val HOST = stringPreferencesKey("host")
        val PORT = intPreferencesKey("port")
        val FINGERPRINT = stringPreferencesKey("fingerprint")
        val SECRET = stringPreferencesKey("secret_encrypted")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }
}