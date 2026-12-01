package io.lokki.compiler.fir

import io.lokki.compiler.FINALIZE
import io.lokki.compiler.InterceptionMark
import io.lokki.compiler.MockablePatterns
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.containingClassLookupTag
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.declarations.getStringArgument
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.declarations.utils.isCompanion
import org.jetbrains.kotlin.fir.declarations.utils.isInline
import org.jetbrains.kotlin.fir.declarations.utils.isInlineOrValue
import org.jetbrains.kotlin.fir.declarations.utils.isTailRec
import org.jetbrains.kotlin.fir.declarations.utils.modality
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.packageFqName
import org.jetbrains.kotlin.fir.resolve.providers.firProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertyAccessorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.isUnit
import org.jetbrains.kotlin.fir.unwrapFakeOverrides
import org.jetbrains.kotlin.load.kotlin.PackagePartClassUtils
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.name.Name

internal fun FirRegularClassSymbol.isOpenedInBytecode(session: FirSession): Boolean =
    classKind == ClassKind.CLASS &&
        (mark() == InterceptionMark.CURRENT || isUnmarkedSource(session) || isOpenedInThisCompilation(session))

internal fun FirRegularClassSymbol.effectiveModality(session: FirSession): Modality? =
    if (modality == Modality.FINAL && isOpenedInBytecode(session)) Modality.OPEN else modality

internal fun FirCallableSymbol<*>.isOpenedInBytecode(session: FirSession): Boolean {
    val declaration = unwrapFakeOverrides().let { (it as? FirPropertyAccessorSymbol)?.propertySymbol ?: it }
    if (declaration.mark() == InterceptionMark.CURRENT) return true
    val owner = declaration.containingClassLookupTag()?.toRegularClassSymbol(session) ?: return false
    val inline = if (declaration is FirPropertySymbol) declaration.getterSymbol?.isInline == true else declaration.isInline
    val opened = owner.isUnmarkedSource(session) || owner.isOpenedInThisCompilation(session)
    return opened && !inline && !declaration.isTailRec
}

internal fun FirCallableSymbol<*>.isClassFinalizer(session: FirSession): Boolean {
    if (this !is FirNamedFunctionSymbol || name.asString() != FINALIZE) return false
    if (valueParameterSymbols.isNotEmpty() || receiverParameterSymbol != null) return false
    if (contextParameterSymbols.isNotEmpty() || !resolvedReturnType.isUnit) return false
    val declared = unwrapFakeOverrides()
    val owner = declared.containingClassLookupTag()?.toRegularClassSymbol(session) ?: return false
    return declared.modality != Modality.ABSTRACT && owner.classKind != ClassKind.INTERFACE
}

internal fun FirRegularClassSymbol.isOpenedInThisCompilation(session: FirSession): Boolean =
    matchesInThisCompilation(session.lokkiEnvironment.opened, session)

internal fun FirRegularClassSymbol.isInterceptableInThisCompilation(session: FirSession): Boolean =
    matchesInThisCompilation(session.lokkiEnvironment.intercepted, session)

private fun FirRegularClassSymbol.matchesInThisCompilation(patterns: MockablePatterns?, session: FirSession): Boolean {
    if (patterns == null) return false
    if (origin !is FirDeclarationOrigin.Source || moduleData != session.moduleData || isInlineOrValue) return false
    val outer = classId.outerClassId?.takeIf { isCompanion }
        ?.let { session.symbolProvider.getClassLikeSymbolByClassId(it) as? FirRegularClassSymbol }
    return listOfNotNull(this, outer).any { it.matches(patterns, session) }
}

internal fun FirCallableSymbol<*>.isInterceptableInThisCompilation(session: FirSession): Boolean {
    val patterns = session.lokkiEnvironment.intercepted ?: return false
    val id = callableId ?: return false
    if (origin !is FirDeclarationOrigin.Source || moduleData != session.moduleData) return false
    if (patterns.matches(id) || hasAnnotationFrom(patterns, session)) return true
    val file = session.firProvider.getFirCallableContainerFile(this) ?: return false
    return file.fileClassName(session) in patterns.names || file.annotations.any { annotation ->
        annotation.toAnnotationClassId(session)?.asSingleFqName() in patterns.names
    }
}

private fun FirFile.fileClassName(session: FirSession): FqName {
    val jvmName = annotations.find { it.toAnnotationClassId(session) == JvmStandardClassIds.Annotations.JvmName }
        ?.getStringArgument(StandardNames.NAME)
    return packageFqName.child(Name.identifier(jvmName ?: PackagePartClassUtils.getFilePartShortName(name)))
}

private fun FirRegularClassSymbol.matches(patterns: MockablePatterns, session: FirSession): Boolean =
    patterns.matches(classId) || hasAnnotationFrom(patterns, session)

private fun FirBasedSymbol<*>.hasAnnotationFrom(patterns: MockablePatterns, session: FirSession): Boolean =
    resolvedAnnotationsWithClassIds.any { it.toAnnotationClassId(session)?.asSingleFqName() in patterns.names }

private fun FirRegularClassSymbol.isUnmarkedSource(session: FirSession): Boolean =
    origin is FirDeclarationOrigin.Source && moduleData != session.moduleData && !isInlineOrValue
