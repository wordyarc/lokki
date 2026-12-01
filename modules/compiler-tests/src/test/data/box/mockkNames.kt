package sample

import io.lokki.InjectMockKs
import io.lokki.MockK
import io.lokki.MockKAnnotations
import io.lokki.MockKAnswerScope
import io.lokki.MockKException
import io.lokki.MockKMatcherScope
import io.lokki.MockKStubScope
import io.lokki.MockKVerificationScope
import io.lokki.RelaxedMockK
import io.lokki.SpyK
import io.lokki.every
import io.lokki.isMockKMock
import io.lokki.mockk
import io.lokki.mockkClass
import io.lokki.spyk
import io.lokki.verify

interface Engine {
    fun start(key: String): Int

    fun stop()
}

open class Car(val engine: Engine) {
    open fun drive(speed: Int): String = "driving $speed with ${engine.start("key")}"
}

open class Radio {
    open fun station(): String = "fm"
}

class Fields {
    @MockK
    lateinit var engine: Engine

    @MockK(relaxUnitFun = true)
    lateinit var quiet: Engine

    @RelaxedMockK
    lateinit var relaxed: Engine

    @SpyK
    var radio = Radio()

    @InjectMockKs
    lateinit var car: Car
}

private fun MockKMatcherScope.longKey(): String = match { it.length > 3 }

private fun MockKVerificationScope.shortKey(): String = match { it.length <= 3 }

private infix fun <T, B> MockKStubScope<T, B>.returnsTwice(value: T) = returnsMany(value, value)

private fun MockKAnswerScope<Int, Int>.keyLength(): Int = firstArg<String>().length

fun box(): String {
    val engine = mockk<Engine>(relaxUnitFun = true) { every { start("a") } returns 7 }
    if (engine.start("a") != 7) return "Fail: mockk with a block"
    engine.stop()
    every { engine.start(longKey()) } returnsTwice 42
    if (engine.start("long key") != 42 || engine.start("long key") != 42) return "Fail: helpers on MockK scopes"
    verify { engine.start(shortKey()) }
    every { engine.start("answer") } answers { keyLength() }
    if (engine.start("answer") != 6) return "Fail: helper on MockKAnswerScope"
    try {
        mockk<Engine>().start("unstubbed")
        return "Fail: a strict mock must throw"
    } catch (_: MockKException) {
    }
    if (mockkClass(Engine::class, relaxed = true).start("x") != 0) return "Fail: mockkClass"
    if (!isMockKMock(engine) || isMockKMock(engine, regular = false, spy = true)) return "Fail: isMockKMock of a mock"

    every { engine.start("key") } returns 9
    val car = spyk(Car(engine))
    if (car.drive(3) != "driving 3 with 9") return "Fail: spyk calls the original"
    every { car.drive(any()) } returns "stubbed"
    if (car.drive(1) != "stubbed") return "Fail: spyk is stubbed"
    if (!isMockKMock(car, regular = false, spy = true)) return "Fail: isMockKMock of a spy"
    if (spyk<Radio>(name = "radio").station() != "fm") return "Fail: spyk without an instance"

    val fields = Fields()
    MockKAnnotations.init(fields)
    every { fields.engine.start(any()) } returns 1
    if (fields.car.drive(5) != "driving 5 with 1") return "Fail: @InjectMockKs"
    fields.quiet.stop()
    if (fields.relaxed.start("x") != 0) return "Fail: @RelaxedMockK"
    every { fields.radio.station() } returns "am"
    if (fields.radio.station() != "am") return "Fail: @SpyK"
    return "OK"
}
