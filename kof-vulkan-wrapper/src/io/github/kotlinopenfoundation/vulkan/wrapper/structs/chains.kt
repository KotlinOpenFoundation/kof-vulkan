@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret

/** Copies the [elements] to C structs and returns the first one, or `null` if there are none. */
@VulkanModuleApi
fun ScratchBuffer.writeChain(elements: List<VulkanChainElement>): CPointer<VkBaseOutStructure>? =
  linkChain(elements) { it.writeChainElement(this) }

/** Returns the first of the C structs that Vulkan fills for the [keys], or `null` if there are none. */
@VulkanModuleApi
fun ScratchBuffer.allocateChain(keys: List<VulkanChainKey<Any>>): CPointer<VkBaseOutStructure>? =
  linkChain(keys) { it.allocate(this) }

/** Reads the chain that [allocateChain] returned for the same [keys]. */
@VulkanModuleApi
fun <T : Any> readChain(keys: List<VulkanChainKey<T>>, first: COpaquePointer?): List<T> {
  var next = first?.reinterpret<VkBaseOutStructure>()
  return keys.map { key ->
    val struct = checkNotNull(next) { "The chain has fewer structs than the ${keys.size} that were queried" }
    next = struct.pointed.pNext
    key.read(struct)
  }
}

/** Returns the struct of the [key] from the structs that were queried. */
@VulkanModuleApi
fun <T : Any> List<Any>.structOf(key: VulkanChainKey<T>): T =
  requireNotNull(key.findIn(this)) { "The struct for the key $key was not queried" }

private inline fun <T> linkChain(
  items: List<T>,
  nativeStruct: (T) -> CPointer<VkBaseOutStructure>,
): CPointer<VkBaseOutStructure>? {
  var first: CPointer<VkBaseOutStructure>? = null
  for (item in items) {
    val added = nativeStruct(item)
    if (first == null) {
      first = added
    } else {
      append(added, first)
    }
  }
  return first
}

private fun append(added: CPointer<VkBaseOutStructure>, first: CPointer<VkBaseOutStructure>) {
  // the chain has an end, as each raw struct can only be used once
  val last = generateSequence(first) { it.pointed.pNext }.last()
  last.pointed.pNext = added
}
