package io.lokki.compiler.ir.generate

import io.lokki.compiler.ir.LokkiIrContext
import io.lokki.compiler.ir.contains
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.backend.jvm.ir.getJvmNameFromAnnotation
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.irAnnotation
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irReturn
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationParent
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.Name

internal const val ORIGINAL = "\$lokkiOriginal"

internal fun IrSimpleFunction.originalName(suffix: String = ORIGINAL): Name {
    val name = getJvmNameFromAnnotation() ?: (correspondingPropertySymbol?.owner ?: this).name.asString()
    return Name.identifier("$name$suffix")
}

internal val IrSimpleFunction.omitsArgumentsOfItself: Boolean
    get() = body?.contains { call ->
        call is IrCall && call.symbol == symbol &&
            parameters.any { it.varargElementType == null && call.arguments[it.indexInParameters] == null }
    } == true

internal fun IrDeclarationContainer.addOriginal(
    lokki: LokkiIrContext,
    function: IrSimpleFunction,
    name: Name = function.originalName(),
    visibility: DescriptorVisibility = DescriptorVisibilities.PUBLIC,
    modality: Modality = Modality.FINAL,
    overriding: IrSimpleFunction? = null,
    keepsDefaults: Boolean = function.omitsArgumentsOfItself,
): IrSimpleFunction {
    val original = function.deepCopyWithSymbols(this as IrDeclarationParent)
    original.name = name
    original.origin = lokki.origin
    original.visibility = visibility
    original.modality = modality
    original.overriddenSymbols = listOfNotNull(overriding?.symbol)
    original.correspondingPropertySymbol = null
    original.metadata = null
    original.attributeOwnerId = original
    original.annotations = listOf(
        DeclarationIrBuilder(lokki.pluginContext, original.symbol).irAnnotation(lokki.symbols.jvmSynthetic)
    )
    if (!keepsDefaults) original.parameters.forEach { it.defaultValue = null }
    declarations += original
    return original
}

internal fun IrClass.addMemberOriginal(lokki: LokkiIrContext, function: IrSimpleFunction): IrSimpleFunction {
    val original = addOriginal(lokki, function, visibility = DescriptorVisibilities.PRIVATE)
    val self = original.dispatchReceiverParameter!!.symbol
    original.body?.transformChildrenVoid(object : IrElementTransformerVoid() {
        override fun visitCall(expression: IrCall): IrExpression {
            val receiver = expression.dispatchReceiver as? IrGetValue
            if (expression.symbol == original.symbol && receiver?.symbol != self) expression.symbol = function.symbol
            return super.visitCall(expression)
        }
    })
    return original
}

internal fun IrSimpleFunction.forwardTo(lokki: LokkiIrContext, target: IrSimpleFunction) {
    isTailrec = false
    body = DeclarationIrBuilder(lokki.pluginContext, symbol).irBlockBody {
        +irReturn(
            irCall(target.symbol, returnType, typeParameters.map { it.defaultType }).apply {
                parameters.forEach { arguments[it.indexInParameters] = irGet(it) }
            }
        )
    }
}
