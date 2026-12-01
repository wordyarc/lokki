package io.lokki.it

import io.lokki.every
import io.lokki.it.mockable.Odometer
import io.lokki.mock
import io.lokki.spy
import io.lokki.verify
import kotlin.test.Test
import kotlin.test.assertEquals

class MockableClassTest {
    @Test
    fun finalClassOfMockablePackageIsMocked() {
        val odometer = mock<Odometer>()
        every { odometer.read() } returns 120

        assertEquals(120, odometer.read())
        verify { odometer.read() }
    }

    @Test
    fun originalOfOpenedMemberCallsTheStubbedMember() {
        val odometer = mock<Odometer>()
        every { odometer.read() } returns 120
        every { odometer.trip(any()) } answers { callOriginal() }

        assertEquals(20, odometer.trip(100))
    }

    @Test
    fun tailrecMemberIsMockedAndItsOriginalStaysALoop() {
        val odometer = mock<Odometer>()
        every { odometer.rollover(any(), any()) } answers { callOriginal() }
        every { odometer.rollover(5) } returns 42

        assertEquals(42, odometer.rollover(5))
        assertEquals(0, odometer.rollover(1_000_000, limit = 1))
    }

    @Test
    fun privateRecursionWithAnOmittedDefaultRunsTheOriginal() {
        assertEquals(3, Odometer(120).digits())
        assertEquals(3, spy(Odometer(120)).digits())
    }
}
