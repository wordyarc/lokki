// RUN_PIPELINE_TILL: FRONTEND
// RENDER_DIAGNOSTICS_FULL_TEXT

package sample

import io.lokki.MockK
import io.lokki.MockKMatcherScope
import io.lokki.SpyK
import io.lokki.every
import io.lokki.mockk
import io.lokki.mockkClass
import io.lokki.spyk

interface Car {
    fun drive(speed: Int): String
}

class Bolt

open class Engine(val power: Int)

class Fields {
    <!LOKKI_MOCK_PROPERTY_NOT_MUTABLE!>@MockK<!>
    val car: Car = mockk()

    @SpyK
    lateinit var engine: Engine
}

fun MockKMatcherScope.fast(): Int = more(100)

fun <T : Any> test(type: kotlin.reflect.KClass<T>) {
    val car = mockk<Car>()
    <!LOKKI_STUB_WITHOUT_ANSWER!>every<!> { car.drive(fast()) }
    mockk<<!LOKKI_TYPE_NOT_MOCKABLE!>Bolt<!>>()
    mockkClass(<!LOKKI_TYPE_ARGUMENT_NOT_CONCRETE!>type<!>)
    spyk<Engine>()
    spyk(<!LOKKI_TYPE_NOT_MOCKABLE!>Bolt()<!>)
}
