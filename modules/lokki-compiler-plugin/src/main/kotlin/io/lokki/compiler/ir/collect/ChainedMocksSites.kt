package io.lokki.compiler.ir.collect

import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.declarations.name
import org.jetbrains.kotlin.ir.util.fileOrNull

internal fun MockSite.Mocked.chainedMocksSite(declaration: IrDeclaration): String? =
    if (types.chained) null else declaration.chainedMocksTarget?.chainedMocksSite

internal val IrDeclaration.acceptsChainedMocks: Boolean
    get() = when (this) {
        is IrVariable -> origin == IrDeclarationOrigin.DEFINED && !name.isSpecial
        is IrProperty -> !name.isSpecial
        is IrSimpleFunction -> correspondingPropertySymbol == null && !name.isSpecial
        is IrClass -> !name.isSpecial
        else -> false
    }

internal val IrDeclaration.chainedMocksSite: String?
    get() {
        val file = fileOrNull?.takeIf { startOffset >= 0 } ?: return null
        val declaration = when (this) {
            is IrVariable -> "${if (isVar) "var" else "val"} $name"
            is IrProperty -> "${if (isVar) "var" else "val"} $name"
            is IrSimpleFunction -> "fun $name"
            is IrClass -> when {
                isCompanion -> "companion object"
                kind == ClassKind.OBJECT -> "object $name"
                kind == ClassKind.INTERFACE -> "interface $name"
                else -> "class $name"
            }
            else -> return null
        }
        return "'$declaration' (${file.name}:${file.fileEntry.getLineNumber(startOffset) + 1})"
    }

private val IrDeclaration.chainedMocksTarget: IrDeclaration?
    get() = if (acceptsChainedMocks) this else (parent as? IrDeclaration)?.chainedMocksTarget
