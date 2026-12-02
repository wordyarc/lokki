// FILE: test.kt
package sample

import io.lokki.LokkiException
import io.lokki.Mock
import io.lokki.MockAnnotations
import io.lokki.RelaxedMock
import io.lokki.mock

interface Door {
    fun open(): Boolean
}

interface Car {
    fun door(): Door
}

class Wrapper(val car: Car)

class Fields {
    @RelaxedMock
    lateinit var relaxed: Car

    @Mock
    lateinit var strict: Car
}

class Garage {
    val car: Car = mock(relaxed = true)

    val lazyCar by lazy { mock<Car>(relaxed = true) }
}

class Holder {
    val car: Car

    init {
        car = mock(relaxed = true)
    }
}

fun wrapped(): Wrapper = Wrapper(mock(relaxed = true))

private fun hint(car: Car): String? =
    try {
        car.door()
        null
    } catch (e: LokkiException) {
        e.message?.substringAfter("$car.door(); stub the call or annotate ")
    }

fun box(): String {
    val fields = Fields()
    MockAnnotations.init(fields)
    val relaxedByInit = Fields()
    MockAnnotations.init(relaxedByInit, relaxed = true)
    val make = { mock<Car>(relaxed = true) }
    val sites = listOf(
        fields.relaxed to "'var relaxed' (test.kt:22)",
        relaxedByInit.strict to "'var strict' (test.kt:25)",
        Garage().car to "'val car' (test.kt:29)",
        Garage().lazyCar to "'val lazyCar' (test.kt:31)",
        Holder().car to "'class Holder' (test.kt:34)",
        wrapped().car to "'fun wrapped' (test.kt:42)",
        make() to "'val make' (test.kt:57)",
    )
    for ((car, site) in sites) {
        val hint = hint(car)
        if (hint != "$site with @ChainedMocks") return "Fail $site: $hint"
    }
    return "OK"
}
