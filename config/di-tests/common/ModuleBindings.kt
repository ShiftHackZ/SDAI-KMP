package com.shifthackz.aisdv1.test.di

import kotlin.reflect.KClass
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.definition.indexKey
import org.koin.core.module.Module
import org.koin.core.qualifier.Qualifier

/**
 * Registered lookup types for one Koin module. Reading its keys leaves factories and eager services untouched.
 *
 * @author Dmitriy Moroz
 */
@OptIn(KoinInternalApi::class)
internal fun Module.bindingKeys(): Set<BindingKey> = mappings.values.toSet().flatMap { factory ->
    val definition = factory.beanDefinition
    (listOf(definition.primaryType) + definition.secondaryTypes).mapNotNull { type ->
        val key = indexKey(type, definition.qualifier, definition.scopeQualifier)
        if (mappings[key] !== factory) return@mapNotNull null
        BindingKey(type, definition.qualifier, definition.scopeQualifier)
    }
}.toSet()

/**
 * Type, qualifier and scope used to look up a dependency.
 *
 * @param type Type exposed by the definition.
 * @param qualifier Optional qualifier specified by the consumer.
 * @param scope Scope that owns the definition.
 * @author Dmitriy Moroz
 */
internal data class BindingKey(val type: KClass<*>, val qualifier: Qualifier?, val scope: Qualifier)

/**
 * Modules explicitly included by a production aggregator.
 *
 * @author Dmitriy Moroz
 */
@OptIn(KoinInternalApi::class)
internal fun Module.children(): List<Module> = includedModules.toList()

/**
 * Lookup types directly owned by the module. Included modules are inspected in their own tests.
 *
 * @author Dmitriy Moroz
 */
internal fun Module.bindingTypes(): Set<KClass<*>> = bindingKeys().mapTo(mutableSetOf()) { it.type }
