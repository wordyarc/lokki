// MODULE: main
// INTERCEPTABLE: sample.**
// FILE: main.kt
package sample

object Clock {
    fun now(): Long = 1

    @JvmStatic
    fun zone(): String = "UTC"
}

class Ticket(val number: Int) {
    fun label(): String = "ticket $number"
}

fun today(): String = "monday"

val Int.squared: Int
    get() = this * this

// MODULE: test(main)
// FILE: test.kt
package test

import io.lokki.clearConstructorMockk
import io.lokki.clearStaticMockk
import io.lokki.every
import io.lokki.isMockKMock
import io.lokki.lokkiScope
import io.lokki.mockkConstructor
import io.lokki.mockkObject
import io.lokki.mockkStatic
import io.lokki.unmockkAll
import io.lokki.unmockkConstructor
import io.lokki.unmockkObject
import io.lokki.unmockkStatic
import io.lokki.verify
import sample.Clock
import sample.Ticket
import sample.squared
import sample.today

private fun check(name: String, block: () -> String?): String? = lokkiScope { block()?.let { "Fail: $name: $it" } }

fun box(): String {
    val failures = listOf(
        check("mockkObject") {
            mockkObject(Clock)
            every { Clock.now() } returns 5
            if (Clock.now() != 5L) return@check "stub"
            if (!isMockKMock(Clock, regular = false, objectMock = true)) return@check "isMockKMock"
            unmockkObject(Clock)
            if (Clock.now() != 1L) return@check "unmockkObject"
            var inBlock = 0L
            mockkObject(Clock, recordPrivateCalls = true) {
                every { Clock.now() } returns 6
                inBlock = Clock.now()
            }
            if (inBlock != 6L || Clock.now() != 1L) "block" else null
        },
        check("mockkStatic of a function") {
            mockkStatic(::today)
            every { today() } returns "friday"
            if (today() != "friday") return@check "stub"
            verify { today() }
            clearStaticMockk(::today)
            if (today() != "monday") return@check "clearStaticMockk"
            unmockkStatic(::today)
            var inBlock = ""
            mockkStatic(::today) {
                every { today() } returns "sunday"
                inBlock = today()
            }
            if (inBlock != "sunday" || today() != "monday") "block" else null
        },
        check("mockkStatic of a property") {
            mockkStatic(Int::squared)
            every { 3.squared } returns 0
            if (3.squared != 0) return@check "stub"
            clearStaticMockk(Int::squared)
            if (3.squared != 9) return@check "clearStaticMockk"
            unmockkStatic(Int::squared)
            var inBlock = 0
            mockkStatic(Int::squared) {
                every { 2.squared } returns 1
                inBlock = 2.squared
            }
            if (inBlock != 1 || 2.squared != 4) "block" else null
        },
        check("mockkStatic of a file") {
            mockkStatic("sample.MainKt")
            every { today() } returns "friday"
            if (today() != "friday") return@check "stub"
            unmockkStatic("sample.MainKt")
            if (today() != "monday") return@check "unmockkStatic"
            var inBlock = ""
            mockkStatic("sample.MainKt") {
                every { today() } returns "sunday"
                inBlock = today()
            }
            if (inBlock != "sunday" || today() != "monday") "block" else null
        },
        check("mockkStatic of a class") {
            mockkStatic(Clock::class)
            every { Clock.zone() } returns "MSK"
            if (Clock.zone() != "MSK") return@check "stub"
            clearStaticMockk(Clock::class, answers = false)
            if (Clock.zone() != "MSK") return@check "clearStaticMockk keeps answers"
            unmockkStatic(Clock::class)
            if (Clock.zone() != "UTC") return@check "unmockkStatic"
            var inBlock = ""
            mockkStatic(Clock::class) {
                every { Clock.zone() } returns "CET"
                inBlock = Clock.zone()
            }
            if (inBlock != "CET" || Clock.zone() != "UTC") "block" else null
        },
        check("mockkConstructor") {
            mockkConstructor(Ticket::class)
            every { anyConstructed<Ticket>().label() } returns "mocked"
            if (Ticket(1).label() != "mocked") return@check "stub"
            clearConstructorMockk(Ticket::class)
            if (Ticket(1).label() != "ticket 1") return@check "clearConstructorMockk"
            unmockkConstructor(Ticket::class)
            var inBlock = ""
            mockkConstructor(Ticket::class) {
                every { anyConstructed<Ticket>().label() } returns "in block"
                inBlock = Ticket(2).label()
            }
            if (inBlock != "in block" || Ticket(2).label() != "ticket 2") "block" else null
        },
        check("unmockkAll") {
            mockkObject(Clock)
            every { Clock.now() } returns 5
            unmockkAll()
            if (Clock.now() != 1L) "the redirect is still set" else null
        },
    )
    return failures.filterNotNull().firstOrNull() ?: "OK"
}
