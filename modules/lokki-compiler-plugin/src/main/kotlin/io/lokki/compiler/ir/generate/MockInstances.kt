package io.lokki.compiler.ir.generate

import io.lokki.compiler.BuildConfig
import io.lokki.compiler.CoreClass
import io.lokki.compiler.CoreConstructor
import io.lokki.compiler.CoreFunction
import io.lokki.compiler.ParameterNames
import io.lokki.compiler.ir.LokkiSymbols
import io.lokki.compiler.ir.ObjectRedirect
import io.lokki.compiler.ir.Redirect
import io.lokki.compiler.ir.argument
import io.lokki.compiler.ir.buildLambda
import io.lokki.compiler.ir.collect.MockForm
import io.lokki.compiler.ir.collect.MockedTypes
import io.lokki.compiler.ir.collect.mockedClass
import io.lokki.compiler.ir.irInvoke
import io.lokki.compiler.ir.irJavaClass
import io.lokki.compiler.ir.toLambda
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.irAs
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irNull
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.builders.irTemporary
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrBlock
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isEnumClass
import org.jetbrains.kotlin.ir.util.isInterface
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.render

internal val MOCK_FLAGS = listOf(
    ParameterNames.RELAXED to BuildConfig.FLAG_RELAXED,
    ParameterNames.RELAX_UNIT_FUN to BuildConfig.FLAG_RELAX_UNIT_FUN,
)

internal val IrAnnotation.mockFlags: Int
    get() = MOCK_FLAGS.fold(0) { flags, (name, flag) ->
        if ((argument(name) as? IrConst)?.value == true) flags or flag else flags
    }

internal val RECORD_PRIVATE_FLAG = ParameterNames.RECORD_PRIVATE_CALLS to BuildConfig.FLAG_RECORD_PRIVATE_CALLS

internal val IrConstructorCall.recordsPrivateCalls: Int
    get() = if ((argument(ParameterNames.RECORD_PRIVATE_CALLS) as? IrConst)?.value == false) {
        0
    } else {
        BuildConfig.FLAG_RECORD_PRIVATE_CALLS
    }

internal val MockForm.spyFlags: Int
    get() = if (this == MockForm.Delegation) BuildConfig.FLAG_SPY or BuildConfig.FLAG_DELEGATE else BuildConfig.FLAG_SPY

internal fun IrBuilderWithScope.irSpec(
    symbols: LokkiSymbols,
    name: IrExpression,
    flags: IrExpression,
    chainedMocksSite: String? = null,
): IrExpression =
    irInvoke(symbols[CoreConstructor.MOCK_SPEC], name, flags, chainedMocksSite?.let(::irString) ?: irNull())

internal fun IrBuilderWithScope.irConstruct(
    mock: IrClass,
    typeArguments: List<IrType>,
    arguments: List<IrExpression>,
): IrExpression =
    irCallConstructor(mock.primaryConstructor!!.symbol, typeArguments).apply {
        type = mock.typeWith(typeArguments)
        arguments.forEachIndexed { index, argument -> this.arguments[index] = argument }
    }

internal fun IrBuilderWithScope.irNewMock(
    symbols: LokkiSymbols,
    mock: IrClass,
    types: MockedTypes,
    spec: IrExpression,
): IrExpression = irInstance(symbols, mock, types, listOf(spec))

internal fun IrBuilderWithScope.irDelegatingSpy(
    symbols: LokkiSymbols,
    mock: IrClass,
    types: MockedTypes,
    instance: IrExpression,
    spec: IrExpression,
): IrExpression = irInstance(symbols, mock, types, listOf(instance, spec))

internal fun IrBuilderWithScope.irFactory(symbols: LokkiSymbols, mock: IrClass, types: MockedTypes): IrExpression {
    val factory = context.buildLambda(startOffset, endOffset, context.irBuiltIns.anyType)
    val spec = factory.addValueParameter("spec", symbols[CoreClass.MOCK_SPEC].defaultType)
    factory.body = DeclarationIrBuilder(context, factory.symbol, startOffset, endOffset).irBlockBody {
        +irReturn(irNewMock(symbols, mock, types, irGet(spec)))
    }
    return factory.toLambda(context.irBuiltIns)
}

internal fun IrBuilderWithScope.irRedirect(
    symbols: LokkiSymbols,
    mock: IrClass,
    target: IrExpression,
    redirect: Redirect,
    flags: IrExpression? = null,
): IrExpression {
    if (redirect is ObjectRedirect && redirect.target.isEnumClass) {
        return irBlock {
            val entry = irTemporary(target)
            +irRedirect(symbols, mock, irGet(entry), redirect, flags) { irGet(entry) }
        }
    }
    return irRedirect(symbols, mock, target, redirect, flags) { null }
}

private fun IrBuilderWithScope.irRedirect(
    symbols: LokkiSymbols,
    mock: IrClass,
    target: IrExpression,
    redirect: Redirect,
    flags: IrExpression?,
    receiver: IrBuilderWithScope.() -> IrExpression?,
): IrExpression {
    val install = context.buildLambda(startOffset, endOffset, context.irBuiltIns.unitType)
    val value = install.addValueParameter("redirect", context.irBuiltIns.anyNType)
    install.body = DeclarationIrBuilder(context, install.symbol, startOffset, endOffset).irBlockBody {
        +irInvoke(
            redirect.property.setter!!,
            irAs(irGet(value), redirect.redirect.defaultType.makeNullable()),
            receiver = receiver(),
        )
    }
    val arguments = listOfNotNull(
        target,
        irString(redirect.name),
        irFactory(symbols, mock, redirect.site.types),
        install.toLambda(context.irBuiltIns),
        flags,
    )
    val constructor = if (flags == null) CoreConstructor.REDIRECT else CoreConstructor.REDIRECT_WITH_FLAGS
    return irInvoke(symbols[constructor], *arguments.toTypedArray())
}

private fun IrBuilderWithScope.irInstance(
    symbols: LokkiSymbols,
    mock: IrClass,
    types: MockedTypes,
    arguments: List<IrExpression>,
): IrExpression {
    val typeArguments = types.typeArguments
    return when {
        types.type.mockedClass.isInterface -> irConstruct(mock, typeArguments, arguments)
        else -> irAllocate(symbols, mock.typeWith(typeArguments), arguments)
    }
}

private fun IrBuilderWithScope.irAllocate(
    symbols: LokkiSymbols,
    type: IrSimpleType,
    init: List<IrExpression>,
): IrExpression = irBlock {
    val mock = type.classOrFail.owner
    val instance = irTemporary(
        irInvoke(symbols[CoreFunction.ALLOCATE], irJavaClass(symbols, type), type = type, typeArguments = listOf(type))
    )
    +irInvoke(mock.functions.single { it.name == INIT }, *init.toTypedArray(), receiver = irGet(instance))
    +irGet(instance)
}

internal fun IrExpression.replaceConstructorCall(
    type: IrType,
    replacement: (IrConstructorCall) -> IrExpression,
): IrExpression =
    when (this) {
        is IrConstructorCall -> replacement(this)
        is IrCall -> apply { arguments[0] = arguments[0]!!.replaceConstructorCall(type, replacement) }
        is IrBlock -> apply {
            statements[statements.lastIndex] =
                (statements.last() as IrExpression).replaceConstructorCall(type, replacement)
            this.type = type
        }
        else -> error("not a constructor call: ${render()}")
    }
