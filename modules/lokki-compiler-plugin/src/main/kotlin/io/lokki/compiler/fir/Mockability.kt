package io.lokki.compiler.fir

import io.lokki.compiler.MockablePatterns
import io.lokki.compiler.SEALED_WITHOUT_MOCKABLE_SUBCLASS
import io.lokki.compiler.declarationKindProblem
import io.lokki.compiler.memberWithClasses
import io.lokki.compiler.missingMemberClassesProblem
import io.lokki.compiler.missingSupertypesProblem
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.SessionAndScopeSessionHolder
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.caches.getValue
import org.jetbrains.kotlin.fir.canSeeInternalsOf
import org.jetbrains.kotlin.fir.containingClassLookupTag
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.getSealedClassInheritors
import org.jetbrains.kotlin.fir.declarations.getStringArgument
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.declarations.utils.isFinal
import org.jetbrains.kotlin.fir.declarations.utils.isInlineOrValue
import org.jetbrains.kotlin.fir.declarations.utils.visibility
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.resolve.lookupSuperTypes
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.resolve.toRegularClassSymbol
import org.jetbrains.kotlin.fir.resolve.toSymbol
import org.jetbrains.kotlin.fir.resolve.toTypeParameterSymbol
import org.jetbrains.kotlin.fir.scopes.FirTypeScope
import org.jetbrains.kotlin.fir.scopes.getDirectOverriddenSafe
import org.jetbrains.kotlin.fir.scopes.processAllCallables
import org.jetbrains.kotlin.fir.scopes.unsubstitutedScope
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFieldSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.ConeClassLikeType
import org.jetbrains.kotlin.fir.types.ConeDefinitelyNotNullType
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.ConeTypeParameterType
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.isNonPrimitiveArray
import org.jetbrains.kotlin.fir.types.lowerBoundIfFlexible
import org.jetbrains.kotlin.fir.types.type
import org.jetbrains.kotlin.fir.unwrapFakeOverrides
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds

context(context: CheckerContext)
internal fun FirRegularClassSymbol.mockabilityProblem(): String? =
    UNIT_PROBLEM.takeIf { classId == StandardClassIds.Unit } ?: declarationKindProblem(
        classKind,
        effectiveModality(context.session),
        suggestsMockable = isFromFriendKotlinModule(context.session) && !isInlineOrValue,
    ) ?: context.session.lokkiEnvironment.missingClassProblems.getValue(this, context.sessionHolder)

context(context: CheckerContext)
internal fun FirRegularClassSymbol.mockProblem(): String? =
    when {
        effectiveModality(context.session) != Modality.SEALED -> mockabilityProblem()
        hasMockableInheritor() -> null
        else -> SEALED_WITHOUT_MOCKABLE_SUBCLASS
    }

@OptIn(SymbolInternals::class)
context(context: CheckerContext)
private fun FirRegularClassSymbol.hasMockableInheritor(): Boolean =
    fir.getSealedClassInheritors(context.session).any { inheritor ->
        val symbol = context.session.symbolProvider.getClassLikeSymbolByClassId(inheritor) as? FirRegularClassSymbol
        symbol != null && symbol.mockProblem() == null
    }

context(context: CheckerContext)
internal fun FirRegularClassSymbol.restriction(): String? =
    context.session.lokkiEnvironment.restrictions.getValue(this)

context(context: CheckerContext)
internal fun FirRegularClassSymbol.finalMembers(): List<String> =
    context.session.lokkiEnvironment.finalMembers.getValue(this, context.sessionHolder)

context(context: CheckerContext)
internal fun FirRegularClassSymbol.finalDeclaredMembers(): List<String> =
    context.session.lokkiEnvironment.finalDeclaredMembers.getValue(this, context.sessionHolder)

context(holder: SessionAndScopeSessionHolder)
internal fun FirRegularClassSymbol.findMissingClassesProblem(): String? =
    missingSupertypes().takeIf { it.isNotEmpty() }?.let(::missingSupertypesProblem)
        ?: membersWithMissingClasses().takeIf { it.isNotEmpty() }?.let(::missingMemberClassesProblem)

context(holder: SessionAndScopeSessionHolder)
internal fun FirRegularClassSymbol.findFinalMembers(): List<String> {
    if (classKind != ClassKind.CLASS) return emptyList()
    val members = sortedSetOf<String>()
    memberScope().processAllCallables { member ->
        val owner = member.unwrapFakeOverrides().containingClassLookupTag()?.toRegularClassSymbol(holder.session)
        if (member.isFinal && !member.isOpenedInBytecode(holder.session) && member.visibility != Visibilities.Private &&
            !member.hasInlineBody && !member.isClassFinalizer(holder.session) &&
            owner != null && holder.session.moduleData.canSeeInternalsOf(owner.moduleData)
        ) {
            members += member.name.asString()
        }
    }
    return members.toList()
}

context(holder: SessionAndScopeSessionHolder)
internal fun FirRegularClassSymbol.findFinalDeclaredMembers(): List<String> {
    if (classKind != ClassKind.CLASS || holder.session.moduleData.canSeeInternalsOf(moduleData)) return emptyList()
    val scope = memberScope()
    val declared = mutableListOf<FirCallableSymbol<*>>()
    scope.processAllCallables { member ->
        if (member !is FirFieldSymbol && member.visibility == Visibilities.Public && !member.hasInlineBody &&
            member.unwrapFakeOverrides() === member && member.containingClassLookupTag() == toLookupTag() &&
            !scope.overrides(member)
        ) {
            declared += member
        }
    }
    if (declared.isEmpty() || declared.any { !it.isFinal || it.isOpenedInBytecode(holder.session) }) return emptyList()
    return declared.mapTo(sortedSetOf()) { it.name.asString() }.toList()
}

private fun FirTypeScope.overrides(member: FirCallableSymbol<*>): Boolean =
    (member is FirNamedFunctionSymbol || member is FirPropertySymbol) && getDirectOverriddenSafe(member).isNotEmpty()

internal fun FirRegularClassSymbol.findRestriction(session: FirSession, restricted: MockablePatterns?): String? {
    val supertypes = lookupSuperTypes(this, lookupInterfaces = true, deep = true, session)
        .mapNotNull { it.toRegularClassSymbol(session) }
    for (type in listOf(this) + supertypes) {
        val annotation = type.resolvedAnnotationsWithArguments
            .find { it.toAnnotationClassId(session)?.shortClassName == DO_NOT_MOCK }
        if (annotation != null) {
            val advice = annotation.getStringArgument(VALUE)?.trimEnd('.')
            return "'${type.displayName}' is annotated with '$DO_NOT_MOCK'" + advice?.let { ": $it" }.orEmpty()
        }
        if (restricted != null) {
            val marked = type.resolvedAnnotationsWithArguments.firstNotNullOfOrNull { candidate ->
                candidate.toAnnotationClassId(session)?.asSingleFqName()?.takeIf { it in restricted.names }
            }
            if (marked != null) return "'${type.displayName}' is annotated with '$marked'"
            if (restricted.matches(type.classId)) return "'${type.displayName}' is listed in lokki { restricted(...) }"
        }
        if (type.classId in RESTRICTED_TYPES) return "use a real '${type.displayName}' instead"
    }
    return null
}

context(holder: SessionAndScopeSessionHolder)
private fun FirRegularClassSymbol.memberScope(): FirTypeScope =
    unsubstitutedScope(
        holder.session,
        holder.scopeSession,
        withForcedTypeCalculator = true,
        memberRequiredPhase = FirResolvePhase.STATUS,
    )

context(holder: SessionAndScopeSessionHolder)
private fun FirRegularClassSymbol.missingSupertypes(): List<String> =
    lookupSuperTypes(this, lookupInterfaces = true, deep = true, holder.session)
        .filter { it.lookupTag.toSymbol(holder.session) == null }
        .map { it.lookupTag.classId.asFqNameString() }
        .distinct()

context(holder: SessionAndScopeSessionHolder)
private fun FirRegularClassSymbol.membersWithMissingClasses(): Set<String> {
    val members = sortedSetOf<String>()
    val supertypes = lookupSuperTypes(this, lookupInterfaces = true, deep = true, holder.session)
        .mapNotNull { it.toRegularClassSymbol(holder.session) }
    for (type in listOf(this) + supertypes) {
        type.memberScope().processAllCallables { member ->
            val missing = member.erasedClasses().filter { it.lookupTag.toSymbol(holder.session) == null }
            if (missing.isNotEmpty()) {
                val classes = missing.map { it.lookupTag.classId.asFqNameString() }
                members += memberWithClasses(member.name.asString(), classes)
            }
        }
    }
    return members
}

context(holder: SessionAndScopeSessionHolder)
private fun FirCallableSymbol<*>.erasedClasses(): List<ConeClassLikeType> =
    signatureTypes().flatMap { it.erasedClasses() }.distinctBy { it.lookupTag }

private fun FirCallableSymbol<*>.signatureTypes(): List<ConeKotlinType> =
    listOfNotNull(resolvedReturnType, resolvedReceiverType) +
        contextParameterSymbols.map { it.resolvedReturnType } +
        (this as? FirFunctionSymbol<*>)?.valueParameterSymbols.orEmpty().map { it.resolvedReturnType }

context(holder: SessionAndScopeSessionHolder)
private fun ConeKotlinType.erasedClasses(): List<ConeClassLikeType> =
    when (val type = lowerBoundIfFlexible()) {
        is ConeClassLikeType -> when {
            type.lookupTag.toSymbol(holder.session) != null && type.isNonPrimitiveArray ->
                type.typeArguments.single().type?.erasedClasses().orEmpty()
            else -> listOf(type)
        }
        is ConeTypeParameterType ->
            type.toTypeParameterSymbol(holder.session)?.resolvedBounds.orEmpty().flatMap { it.coneType.erasedClasses() }
        is ConeDefinitelyNotNullType -> type.original.erasedClasses()
        else -> emptyList()
    }

private const val UNIT_PROBLEM = "it is an object. To answer a call that returns 'Unit', use 'just Runs'"
private val DO_NOT_MOCK = Name.identifier("DoNotMock")
private val VALUE = Name.identifier("value")
private val RESTRICTED_TYPES = setOf(
    StandardClassIds.Collection,
    StandardClassIds.Map,
    ClassId.fromString("java/io/File"),
    ClassId.fromString("java/nio/file/Path"),
)
