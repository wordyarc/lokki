package io.lokki.internal

import io.lokki.LokkiException
import io.lokki.MethodDescription
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn

@PublishedApi
internal interface GeneratedMock {
    fun `lokki$state`(): MockState

    @JvmSynthetic
    fun `lokki$original`(member: Int, args: Array<Any?>): Any?

    @JvmSynthetic
    suspend fun `lokki$coOriginal`(member: Int, args: Array<Any?>): Any?

    @JvmSynthetic
    fun `lokki$relaxed`(member: Int): Any?

    @JvmSynthetic
    fun `lokki$describe`(member: Int): MethodDescription?

    companion object {
        fun of(instance: Any?): GeneratedMock =
            instance as? GeneratedMock ?: instance?.let(Redirects::find) ?: throw LokkiException(notAMock(instance))

        private fun notAMock(instance: Any?): String {
            instance?.let(::dynamicProxyClass)?.let { proxy ->
                return "the JDK dynamic proxy $proxy is not a lokki mock: stub and verify the mock behind it, " +
                    "or proxy the class of the mock instead of its interfaces (proxyTargetClass = true in Spring AOP)"
            }
            val link = instance?.let(Registration::originalLinkOf) ?: return "$instance is not a lokki mock"
            return "$instance is not a lokki mock: $link returned it from the original implementation, because a " +
                "spy answers a link of a call chain like any call without a stub. Stub the link first to return a " +
                "mock or a spy, such as 'every { … } returns spy(…)'"
        }

        inline fun <T> withoutStateChanges(block: () -> T): T {
            Registration.enter()
            try {
                return block()
            } finally {
                Registration.exit()
            }
        }

        inline fun <T> link(
            receiver: Any?,
            key: String,
            stubs: Boolean,
            noinline factory: ((MockSpec) -> Any)?,
            problem: String?,
            block: () -> T,
        ): T {
            val link = Registration.enterLink(receiver, key, stubs, factory, problem)
            try {
                return block()
            } finally {
                Registration.exitLink(link)
            }
        }

        fun <T> evaluate(dsl: String, block: suspend () -> T): T {
            val result = block.startCoroutineUninterceptedOrReturn(Abandoned)
            if (result === COROUTINE_SUSPENDED) {
                throw LokkiException("a receiver or an argument of $dsl suspended; evaluate it outside the block")
            }
            @Suppress("UNCHECKED_CAST")
            return result as T
        }
    }
}

@PublishedApi
internal class NoRelaxedDefault(internal val type: String, internal val mockable: Boolean, internal val file: String?) {
    constructor(type: String, mockable: Boolean) : this(type, mockable, null)
}

@PublishedApi
internal class ChildMock(internal val factory: (MockSpec) -> Any)
