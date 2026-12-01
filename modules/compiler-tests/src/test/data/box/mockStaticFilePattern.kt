// MODULE: main
// INTERCEPTABLE: sample.ClockKt sample.Utils sample.Named
// FILE: clock.kt
package sample

fun now(): Long = 1

val zone: String
    get() = "utc"

fun nowViaFile(): Long = now()

// FILE: other.kt
package sample

fun other(): String = "other"

// FILE: first.kt
@file:JvmMultifileClass
@file:JvmName("Utils")

package sample

fun first(): String = "first"

// FILE: second.kt
@file:JvmMultifileClass
@file:JvmName("Utils")

package sample

fun second(): String = "second"

// FILE: renamed.kt
@file:JvmName("Named")

package sample

fun named(): String = "named"

// MODULE: test()(main)
// FILE: test.kt
package test

import io.lokki.every
import io.lokki.lokkiScope
import io.lokki.mockStatic
import io.lokki.verify
import sample.first
import sample.named
import sample.now
import sample.nowViaFile
import sample.second
import sample.zone

fun box(): String {
    val result = lokkiScope {
        every { now() } returns 2
        every { zone } returns "cet"
        if (now() != 2L || zone != "cet") return@lokkiScope "Fail file class"
        if (nowViaFile() != 2L) return@lokkiScope "Fail call from main"
        verify(exactly = 2) { now() }

        mockStatic("sample.Utils")
        every { first() } returns "1"
        every { second() } returns "2"
        if (first() != "1" || second() != "2") return@lokkiScope "Fail multifile class"

        mockStatic(::named)
        every { named() } returns "stubbed"
        if (named() != "stubbed") return@lokkiScope "Fail file class named by @JvmName"
        "OK"
    }
    if (result != "OK") return result
    if (now() != 1L || first() != "first" || named() != "named") return "Fail: restored"
    if (runCatching { Class.forName("sample.OtherKt\$LokkiRedirect") }.isSuccess) {
        return "Fail: a file outside the patterns got interception points"
    }
    return "OK"
}
