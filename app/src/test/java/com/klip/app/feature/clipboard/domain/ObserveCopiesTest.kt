package com.klip.app.feature.clipboard.domain

import com.klip.app.feature.clipboard.domain.usecase.ObserveCopies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObserveCopiesTest {

    private val startedAsRoot = mutableListOf<Boolean>()
    private val detector = object : CopyDetector {
        override fun copies(asRoot: Boolean) = flow {
            startedAsRoot += asRoot
            emit(Unit)
        }
    }

    private fun access(mode: CopyMode) = object : CopyAccess {
        override val mode = MutableStateFlow(mode)
        override fun canOpenReader() = true
        override fun refresh() = Unit
        override suspend fun setUpWithRoot() = RootSetup.Done
    }

    private fun firstCopy(mode: CopyMode, appSeen: Boolean) = runBlocking {
        withTimeoutOrNull(200) {
            ObserveCopies(detector, access(mode))(MutableStateFlow(appSeen)).first()
        }
    }

    @Test
    fun rootWatchesWithoutTheAppEverOpening() {
        firstCopy(CopyMode.Root, appSeen = false)
        assertEquals(listOf(true), startedAsRoot)
    }

    @Test
    fun adbGrantWaitsForTheApp() {
        assertNull(firstCopy(CopyMode.Adb, appSeen = false))
        firstCopy(CopyMode.Adb, appSeen = true)
        assertEquals(listOf(false), startedAsRoot)
    }

    @Test
    fun noGrantWatchesNothing() {
        assertNull(firstCopy(CopyMode.None, appSeen = true))
    }
}
