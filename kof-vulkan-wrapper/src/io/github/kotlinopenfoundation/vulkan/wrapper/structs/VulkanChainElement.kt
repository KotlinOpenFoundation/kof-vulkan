@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi

/** A struct that can be passed to Vulkan in the chain (`pNext`) of another struct. */
@SubclassOptInRequired(VulkanModuleApi::class)
interface VulkanChainElement {

  /** Returns the C struct, followed by its own chain. */
  @VulkanModuleApi
  fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure>
}
