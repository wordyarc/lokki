package io.lokki.internal

import kotlin.concurrent.Volatile

@PublishedApi
internal object Registration {
    private val registering = Threads()

    @Volatile
    private var links = emptyArray<Link>()

    @Volatile
    private var originalLinks = emptyArray<OriginalLink>()

    val isActive: Boolean
        get() = registering.containsCurrent()

    fun enter() {
        registering.add()
    }

    fun exit() {
        registering.remove()
        if (originalLinks.isEmpty() || registering.containsCurrent()) return
        val thread = currentThread()
        synchronized(this) { originalLinks = originalLinks.filter { it.thread !== thread }.toTypedArray() }
    }

    fun enterLink(receiver: Any?, key: String, stubs: Boolean, factory: ((MockSpec) -> Any)?, problem: String?): Link? {
        val state = (receiver as? GeneratedMock)?.`lokki$state`() ?: return null
        val link = Link(currentThread(), state, state.descriptor.member(key), stubs, factory, problem)
        synchronized(this) { links += link }
        return link
    }

    fun exitLink(link: Link?) {
        if (link == null) return
        synchronized(this) { links = links.filter { it !== link }.toTypedArray() }
    }

    internal fun takeLink(state: MockState, member: Int): Link? {
        val links = links
        if (links.isEmpty()) return null
        val thread = currentThread()
        val link = links.lastOrNull { it.thread === thread && it.state === state && it.member == member }
        if (link == null || link.taken) return null
        link.taken = true
        return link
    }

    internal fun rememberOriginalLink(value: Any, call: String) {
        val original = OriginalLink(currentThread(), value, call)
        synchronized(this) { originalLinks += original }
    }

    internal fun originalLinkOf(value: Any): String? {
        val originalLinks = originalLinks
        if (originalLinks.isEmpty()) return null
        val thread = currentThread()
        return originalLinks.lastOrNull { it.thread === thread && it.value === value }?.call
    }
}

private class OriginalLink(val thread: Any, val value: Any, val call: String)

@PublishedApi
internal class Link internal constructor(
    internal val thread: Any,
    internal val state: MockState,
    internal val member: Int,
    internal val stubs: Boolean,
    internal val factory: ((MockSpec) -> Any)?,
    internal val problem: String?,
) {
    internal var taken = false
}

internal class Threads {
    @Volatile
    private var threads = emptyArray<Any>()

    fun containsCurrent(): Boolean {
        val threads = threads
        return threads.isNotEmpty() && currentThread() in threads
    }

    fun add() {
        synchronized(this) { threads += currentThread() }
    }

    fun remove() {
        synchronized(this) {
            val index = threads.lastIndexOf(currentThread())
            threads = (threads.take(index) + threads.drop(index + 1)).toTypedArray()
        }
    }
}
