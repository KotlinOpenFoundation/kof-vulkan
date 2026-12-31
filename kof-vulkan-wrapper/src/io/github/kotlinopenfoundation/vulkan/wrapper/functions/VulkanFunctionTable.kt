@file:OptIn(ExperimentalAtomicApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/** Loads the functions of an extension module for a handle, as the companion object of the class [T] with them. */
@VulkanModuleApi
interface VulkanFunctionTable<out T : Any> {

  /** The variants of each function, see [VulkanFunctionSource]. */
  val variantsByFunction: Map<String, List<VulkanFunctionVariant>>

  fun load(source: VulkanFunctionSource): T
}

/**
 * The functions of the extension modules that were loaded for a handle.
 *
 * @param sourceOf Returns what finds the functions with these variants for the handle.
 */
internal class LoadedFunctionTables(
  private val sourceOf: (Map<String, List<VulkanFunctionVariant>>) -> VulkanFunctionSource,
) {

  // only a few modules exist, so searching a list is faster than a map
  private val loadedTables = AtomicReference(emptyList<LoadedTable>())

  /** Loads the functions if this was not done yet; threads that do this at the same time get the same object. */
  fun <T : Any> functionsOf(table: VulkanFunctionTable<T>): T = find(table) ?: load(table)

  private fun <T : Any> load(table: VulkanFunctionTable<T>): T {
    val loaded = LoadedTable(table, table.load(sourceOf(table.variantsByFunction)))
    while (true) {
      val current = loadedTables.load()
      find(table)?.let { return it }
      if (loadedTables.compareAndSet(current, current + loaded)) return checkNotNull(find(table))
    }
  }

  // each entry has the functions that its own table loaded
  @Suppress("UNCHECKED_CAST")
  private fun <T : Any> find(table: VulkanFunctionTable<T>): T? {
    val tables = loadedTables.load()
    // without an iterator, as it is called while commands are recorded
    for (index in tables.indices) {
      if (tables[index].table === table) return tables[index].functions as T
    }
    return null
  }

  private class LoadedTable(val table: VulkanFunctionTable<*>, val functions: Any)
}
