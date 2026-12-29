package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUBPASS_EXTERNAL
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The index of a subpass in a render pass.
 *
 * @param vulkanValue The number in the C structs.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanSubpassIndex(val vulkanValue: UInt) {

  /** Returns the number, or the name of the constant. */
  override fun toString(): String = if (vulkanValue == VK_SUBPASS_EXTERNAL) "External" else vulkanValue.toString()

  companion object {
    /** `VK_SUBPASS_EXTERNAL`: The commands before or after the render pass. */
    val External: VulkanSubpassIndex get() = VulkanSubpassIndex(VK_SUBPASS_EXTERNAL)
  }
}
