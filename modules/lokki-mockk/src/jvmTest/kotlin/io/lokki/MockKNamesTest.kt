package io.lokki

import kotlin.test.Test
import kotlin.test.assertEquals

class MockKNamesTest {
    private val names = mapOf(
        "mockk" to "mock",
        "mockkClass" to "mockClass",
        "spyk" to "spy",
        "mockkObject" to "mockObject",
        "unmockkObject" to "unmockObject",
        "mockkStatic" to "mockStatic",
        "unmockkStatic" to "unmockStatic",
        "clearStaticMockk" to "clearStaticMock",
        "mockkConstructor" to "mockConstructor",
        "unmockkConstructor" to "unmockConstructor",
        "clearConstructorMockk" to "clearConstructorMock",
        "unmockkAll" to "unmockAll",
        "isMockKMock" to "isMock",
    )

    @Test
    fun testMockKNamesRepeatSignaturesOfLokkiFunctions() {
        val aliases = signatures("io.lokki.MockKKt") { names[it] ?: "unexpected $it" }
        val functions = signatures("io.lokki.MockKt") { it.takeIf(names.values::contains) }
        assertEquals(
            functions.joinToString("\n"),
            aliases.joinToString("\n"),
            "Each MockK name of lokki-mockk must have the signature of the lokki function it stands for, " +
                "and each overload of that function must have a MockK name: " +
                "the compiler plugin treats both the same way",
        )
    }

    private fun signatures(facade: String, name: (String) -> String?): List<String> =
        Class.forName(facade).declaredMethods.mapNotNull { method ->
            val declared = method.name.removeSuffix(DEFAULT_SUFFIX)
            val parameters = method.parameterTypes.joinToString { it.name }
            val result = method.returnType.name
            name(declared)?.let { "$it${method.name.removePrefix(declared)}($parameters): $result" }
        }.sorted()

    private companion object {
        const val DEFAULT_SUFFIX = "\$default"
    }
}
