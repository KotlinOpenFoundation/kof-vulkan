@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * Selects a struct that Vulkan fills in the chain (`pNext`) of another one, and gets it from the result.
 * It is the companion object of the class [T], so the name of the class can be used.
 */
@SubclassOptInRequired(VulkanModuleApi::class)
interface VulkanChainKey<out T : Any> {

  /** Returns a single C struct without a chain, which Vulkan can fill. */
  @VulkanModuleApi
  fun allocate(scratch: ScratchBuffer): CPointer<VkBaseOutStructure>

  /**
   * Allocates the lists of a struct that [allocate] returned and for which Vulkan has returned the sizes.
   * Returns whether there are lists, so that Vulkan has to be called again to fill them.
   */
  @VulkanModuleApi
  fun allocateLists(native: CPointer<VkBaseOutStructure>, scratch: ScratchBuffer): Boolean = false

  /** Reads the struct that [allocate] returned. */
  @VulkanModuleApi
  fun read(native: CPointer<VkBaseOutStructure>): T

  /** Returns the struct of this key, or `null` if it is not one of the [structs]. */
  @VulkanModuleApi
  fun findIn(structs: List<Any>): T?
}
