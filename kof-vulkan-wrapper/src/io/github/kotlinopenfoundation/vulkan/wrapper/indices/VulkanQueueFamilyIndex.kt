package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUEUE_FAMILY_EXTERNAL
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUEUE_FAMILY_IGNORED
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The index of a queue family of a physical device.
 *
 * @param vulkanValue The number in the C structs.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanQueueFamilyIndex(val vulkanValue: UInt) {

  /** Returns the number, or the name of the constant. */
  override fun toString(): String = when (vulkanValue) {
    VK_QUEUE_FAMILY_IGNORED -> "Ignored"
    VK_QUEUE_FAMILY_EXTERNAL -> "External"
    else -> vulkanValue.toString()
  }

  companion object {
    /** `VK_QUEUE_FAMILY_IGNORED`: A barrier does not transfer the ownership to another queue family. */
    val Ignored: VulkanQueueFamilyIndex get() = VulkanQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)

    /** `VK_QUEUE_FAMILY_EXTERNAL`: The queues of other Vulkan instances on the same device and driver. */
    val External: VulkanQueueFamilyIndex get() = VulkanQueueFamilyIndex(VK_QUEUE_FAMILY_EXTERNAL)
  }
}
