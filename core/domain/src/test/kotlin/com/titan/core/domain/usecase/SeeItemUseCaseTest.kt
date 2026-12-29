package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeUnlockRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeeItemUseCaseTest {

    private val unlocks = FakeUnlockRepository()
    private var now = 1_000L
    private val see = SeeItemUseCase(unlocks) { now }

    @Test
    fun `opening a stored piece marks it seen once, keeping the first date`() =
        runTest {
            unlocks.own("cape")

            see("cape")
            now = 2_000L
            see("cape")

            assertEquals(1_000L, unlocks.observeOwned().first().single().seenAt)
        }

    @Test
    fun `a piece not stored is left alone`() =
        runTest {
            see("crown")
            see("rocket_boots")

            assertNull(unlocks.seenAt["crown"])
            assertEquals(emptyMap<String, Long>(), unlocks.seenAt)
        }
}
