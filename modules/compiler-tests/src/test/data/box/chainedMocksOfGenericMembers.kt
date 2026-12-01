// FILE: chained.kt
@file:ChainedMocks

package sample

import io.lokki.ChainedMocks
import io.lokki.mock
import java.util.concurrent.ExecutorService

fun relaxedApi(): Api = mock(relaxed = true)

fun relaxedExecutor(): ExecutorService = mock(relaxed = true)

fun <E> relaxedSource(): Source<E> = mock(relaxed = true)

// FILE: test.kt
package sample

import io.lokki.LokkiException
import io.lokki.every
import io.lokki.mock
import java.util.concurrent.Callable

interface Box<T> {
    fun value(): T
    fun size(): Int
    fun <R> map(): Box<R>
}

interface Api {
    fun <T> exchange(type: Class<T>): Box<T>
    fun <T> many(): Box<List<T>>
    fun <T : Comparable<T>> sorted(): Box<T>
    fun <K, V> pairs(): Map<K, Box<V>>
    fun <T> convert(): T
}

interface Source<E> {
    fun box(): Box<E>
    fun next(): Source<List<E>>
}

private fun message(block: () -> Any?): String =
    try {
        "no exception: ${block()}"
    } catch (e: LokkiException) {
        e.message!!
    }

fun box(): String {
    val api = relaxedApi()
    val box = api.exchange(String::class.java)
    if (!"$box".startsWith("Box(child of #")) return "Fail child of a generic member: $box"
    if (box !== api.exchange(String::class.java)) return "Fail child cache"
    if (box.size() != 0) return "Fail relaxed child"
    val value: Any? = box.value()
    if (value != null) return "Fail value of an erased type argument: $value"
    if (box.map<Int>().size() != 0) return "Fail generic member of a child"

    val many: Any? = api.many<String>().value()
    if (many != emptyList<String>()) return "Fail nested type argument: $many"
    if (api.sorted<String>().size() != 0) return "Fail bounded type parameter"
    if (api.pairs<String, Int>() != emptyMap<String, Box<Int>>()) return "Fail default before child"
    val converted = message { api.convert<String>() }
    if (!converted.startsWith("relaxed mock has no default for type parameter T")) return "Fail: $converted"

    every { api.exchange(Int::class.java).size() } returns 3
    if (api.exchange(Int::class.java).size() != 3) return "Fail stub on a child of a generic member"

    val future = relaxedExecutor().submit(Callable { "x" })
    if (!"$future".startsWith("Future(child of #")) return "Fail Java generic member: $future"
    if (future.isDone) return "Fail relaxed Java child"

    val source = relaxedSource<String>()
    if (source.box().size() != 0) return "Fail type parameter of the mock class"
    val next = message { source.next() }
    if (next != "relaxed mock has no default for Source<List<E>> returned by $source.next(); stub the call") {
        return "Fail expanding type: $next"
    }

    val plain = mock<Api>(relaxed = true)
    val hinted = message { plain.exchange(String::class.java) }
    val hint = "relaxed mock has no default for Box<T> returned by $plain.exchange(class java.lang.String); stub " +
        "the call or annotate the declaration in test.kt that creates the mock with @ChainedMocks"
    if (hinted != hint) return "Fail hint: $hinted"
    val parser = mock<Source<String>>(relaxed = true)
    val expanding = message { parser.next() }
    if (expanding != "relaxed mock has no default for Source<List<String>> returned by $parser.next(); stub the call") {
        return "Fail hint for an expanding type: $expanding"
    }
    return "OK"
}
