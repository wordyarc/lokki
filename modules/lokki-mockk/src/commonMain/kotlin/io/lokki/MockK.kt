package io.lokki

import io.lokki.internal.LokkiIntrinsic
import io.lokki.internal.pluginNotApplied
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KProperty

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK)
public inline fun <reified T : Any> mockk(
    name: String? = null,
    relaxed: Boolean = false,
    vararg moreInterfaces: KClass<*>,
    relaxUnitFun: Boolean = false,
    block: T.() -> Unit = {},
): T = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK)
public inline fun <T : Any> mockkClass(
    type: KClass<T>,
    name: String? = null,
    relaxed: Boolean = false,
    vararg moreInterfaces: KClass<*>,
    relaxUnitFun: Boolean = false,
    block: T.() -> Unit = {},
): T = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.SPY)
public inline fun <reified T : Any> spyk(
    name: String? = null,
    vararg moreInterfaces: KClass<*>,
    recordPrivateCalls: Boolean = false,
    block: T.() -> Unit = {},
): T = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.SPY)
public inline fun <reified T : Any> spyk(
    obj: T,
    name: String? = null,
    vararg moreInterfaces: KClass<*>,
    recordPrivateCalls: Boolean = false,
    block: T.() -> Unit = {},
): T = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_OBJECT)
public fun mockkObject(vararg objects: Any, recordPrivateCalls: Boolean = false): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_OBJECT)
public inline fun mockkObject(
    vararg objects: Any,
    recordPrivateCalls: Boolean = false,
    block: () -> Unit,
): Unit = pluginNotApplied()

public fun unmockkObject(vararg objects: Any) {
    unmockObject(*objects)
}

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public fun mockkStatic(vararg functions: KFunction<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public fun mockkStatic(vararg functions: KProperty<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public inline fun mockkStatic(vararg functions: KFunction<*>, block: () -> Unit): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public inline fun mockkStatic(vararg functions: KProperty<*>, block: () -> Unit): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public fun mockkStatic(vararg classes: String): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public inline fun mockkStatic(vararg classes: String, block: () -> Unit): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public fun mockkStatic(vararg classes: KClass<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_STATIC)
public inline fun mockkStatic(vararg classes: KClass<*>, block: () -> Unit): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.UNMOCK_STATIC)
public fun unmockkStatic(vararg classes: KClass<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.UNMOCK_STATIC)
public fun unmockkStatic(vararg classes: String): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.UNMOCK_STATIC)
public fun unmockkStatic(vararg functions: KFunction<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.UNMOCK_STATIC)
public fun unmockkStatic(vararg functions: KProperty<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.CLEAR_STATIC_MOCK)
public fun clearStaticMockk(
    vararg classes: KClass<*>,
    answers: Boolean = true,
    recordedCalls: Boolean = true,
    childMocks: Boolean = true,
): Unit = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.CLEAR_STATIC_MOCK)
public fun clearStaticMockk(vararg functions: KFunction<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.CLEAR_STATIC_MOCK)
public fun clearStaticMockk(vararg functions: KProperty<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_CONSTRUCTOR)
public fun mockkConstructor(vararg classes: KClass<*>, recordPrivateCalls: Boolean = false): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.MOCK_CONSTRUCTOR)
public inline fun mockkConstructor(
    vararg classes: KClass<*>,
    recordPrivateCalls: Boolean = false,
    block: () -> Unit,
): Unit = pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.UNMOCK_CONSTRUCTOR)
public fun unmockkConstructor(vararg classes: KClass<*>): Unit =
    pluginNotApplied()

@LokkiIntrinsic(LokkiIntrinsic.Kind.CLEAR_CONSTRUCTOR_MOCK)
public fun clearConstructorMockk(
    vararg classes: KClass<*>,
    answers: Boolean = true,
    recordedCalls: Boolean = true,
    childMocks: Boolean = true,
): Unit = pluginNotApplied()

public fun unmockkAll() {
    unmockAll()
}

public fun isMockKMock(
    mock: Any,
    regular: Boolean = true,
    spy: Boolean = false,
    objectMock: Boolean = false,
    staticMock: Boolean = false,
    constructorMock: Boolean = false,
): Boolean = isMock(mock, regular, spy, objectMock, staticMock, constructorMock)

public typealias MockK = Mock

public typealias RelaxedMockK = RelaxedMock

public typealias SpyK = Spy

public typealias InjectMockKs = InjectMocks

public typealias OverrideMockKs = OverrideMocks

public typealias MockKAnnotations = MockAnnotations

public typealias MockKException = LokkiException

public typealias MockKMatcherScope = MatcherScope

public typealias MockKVerificationScope = VerificationScope

public typealias MockKCallCountVerificationScope = CallCountVerificationScope

public typealias MockKCallCountCoVerificationScope = CallCountCoVerificationScope

public typealias MockKAssertScope = AssertScope

public typealias MockKStubScope<T, B> = StubScope<T, B>

public typealias MockKAdditionalAnswerScope<T, B> = AdditionalAnswerScope<T, B>

public typealias MockKAnswerScope<T, B> = AnswerScope<T, B>
