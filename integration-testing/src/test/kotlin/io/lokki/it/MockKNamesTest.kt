package io.lokki.it

import io.lokki.InjectMockKs
import io.lokki.MockK
import io.lokki.MockKAnnotations
import io.lokki.MockKException
import io.lokki.MockKMatcherScope
import io.lokki.RelaxedMockK
import io.lokki.SpyK
import io.lokki.confirmVerified
import io.lokki.every
import io.lokki.isMockKMock
import io.lokki.junit5.MockKExtension
import io.lokki.mockk
import io.lokki.spyk
import io.lokki.verify
import org.junit.jupiter.api.extension.ExtendWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

@ExtendWith(MockKExtension::class)
class MockKNamesTest {
    @MockK
    lateinit var car: Car

    @RelaxedMockK
    lateinit var relaxedCar: Car

    @SpyK
    var workshop = Workshop("lokki", capacity = 1)

    @InjectMockKs
    lateinit var garage: Garage

    @Test
    fun extensionInitializesFieldsInScopeOfTest() {
        every { car.drive(1) } returns "driven"
        assertEquals("driven", garage.leave())

        assertFailsWith<AssertionError> { confirmVerified() }
        verify { car.drive(1) }
        confirmVerified()
        assertEquals("", relaxedCar.drive(1))
    }

    @Test
    fun spyFieldKeepsTheInstance() {
        every { workshop.service(any()) } returns listOf("stubbed")
        assertEquals(listOf("stubbed"), workshop.service(listOf(car)))
        assertEquals(listOf("open"), workshop.log())
    }

    @Test
    fun initAgainKeepsMocks() {
        val car = car
        MockKAnnotations.init(this, relaxed = true)
        assertSame(car, this.car)
    }

    @Test
    fun mocksAndSpiesByMockKNames() {
        val car = mockk<Car>(name = "taxi") { every { drive(longDistance()) } returns "far" }
        assertEquals("far", car.drive(500))
        assertFailsWith<MockKException> { confirmVerified("not a mock") }
        assertTrue(isMockKMock(car))

        val workshop = spyk(Workshop("lokki", capacity = 1))
        every { workshop.service(any()) } returns listOf("spied")
        assertEquals(listOf("spied"), workshop.service(listOf(car)))
        assertTrue(isMockKMock(workshop, regular = false, spy = true))
    }

    private fun MockKMatcherScope.longDistance(): Int = more(100)
}
