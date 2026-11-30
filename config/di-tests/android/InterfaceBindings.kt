package com.shifthackz.aisdv1.test.di

import kotlin.reflect.KClass
import org.koin.core.module.Module

private const val APPLICATION_PACKAGE = "com.shifthackz.aisdv1."
private const val VIEW_MODEL = "androidx.lifecycle.ViewModel"

/**
 * Finds lookup keys that expose implementations of SDAI interfaces. ViewModels are requested by concrete type.
 *
 * @param existingAliases Concrete keys intentionally supported by the owning module.
 * @return Unexpected lookup keys, including their qualifier and scope.
 * @author Dmitriy Moroz
 */
internal fun Module.concreteServiceKeys(vararg existingAliases: KClass<*>): Set<BindingKey> {
    val keys = bindingKeys()
    return keys.filterTo(mutableSetOf()) { key ->
        val type = key.type.java
        type.name.startsWith(APPLICATION_PACKAGE) &&
                !type.isInterface &&
                !type.isViewModel() &&
                type.hasApplicationInterface() &&
                !(key.type in existingAliases && key.qualifier == null && keys.any { contract ->
                    contract.scope == key.scope && contract.qualifier == key.qualifier &&
                            contract.type.java.isInterface && contract.type.java.isAssignableFrom(
                        type
                    )
                })
    }
}

private fun Class<*>.isViewModel(): Boolean =
    name == VIEW_MODEL || superclass?.isViewModel() == true

private fun Class<*>.hasApplicationInterface(): Boolean =
    interfaces.any { it.name.startsWith(APPLICATION_PACKAGE) || it.hasApplicationInterface() } ||
            superclass?.hasApplicationInterface() == true
