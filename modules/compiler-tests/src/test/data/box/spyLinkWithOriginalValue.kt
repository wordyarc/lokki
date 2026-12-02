package sample

import io.lokki.LokkiException
import io.lokki.every
import io.lokki.mock
import io.lokki.spy
import io.lokki.verify

open class Gen {
    open fun root(): String = "real-root"

    open fun other(): String = "real-other"
}

open class Setup(open val gen: Gen) {
    open fun start(): String = gen.root() + "/" + gen.other()
}

open class Holder(open val repo: Gen)

private fun failure(block: () -> Unit): String? =
    try {
        block()
        null
    } catch (e: LokkiException) {
        e.message
    }

private fun hint(value: Gen, spy: Setup): String =
    "$value is not a lokki mock: $spy.getGen() returned it from the original implementation, because a spy " +
        "answers a link of a call chain like any call without a stub. Stub the link first to return a mock or a " +
        "spy, such as 'every { … } returns spy(…)'"

fun box(): String {
    val gen = Gen()
    val existing = Setup(gen)
    val forwarding = spy(existing, name = "forwarding")
    val constructed = spy(Setup(gen), name = "constructed")
    for (spy in listOf(forwarding, constructed)) {
        val stubbed = failure { every { spy.gen.root() } returns "stub" }
        if (stubbed != hint(gen, spy)) return "Fail every: $stubbed"
        val verified = failure { verify { spy.gen.root() } }
        if (verified != hint(gen, spy)) return "Fail verify: $verified"
    }

    val plain = failure { every { gen.root() } returns "stub" }
    if (plain != "$gen is not a lokki mock") return "Fail the same object outside a chain: $plain"

    val repo = mock<Gen>()
    val holder = spy(Holder(repo))
    every { holder.repo.root() } returns "mocked"
    if (repo.root() != "mocked") return "Fail holder of a mock"

    val linked = spy(Setup(gen))
    val own = spy(gen)
    every { linked.gen } returns own
    every { linked.gen.root() } returns "stub"
    if (linked.start() != "stub/real-other") return "Fail stubbed link: ${linked.start()}"
    return "OK"
}
