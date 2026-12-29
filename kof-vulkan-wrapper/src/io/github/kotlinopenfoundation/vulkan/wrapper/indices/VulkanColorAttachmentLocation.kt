package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The location in a fragment shader that writes to a color attachment.
 *
 * @param vulkanValue The number in the C structs.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanColorAttachmentLocation(val vulkanValue: UInt) {

  /** Returns the number, or the name of the constant. */
  override fun toString(): String = if (vulkanValue == VK_ATTACHMENT_UNUSED) "Unused" else vulkanValue.toString()

  companion object {
    /** `VK_ATTACHMENT_UNUSED`: No location writes to the attachment. */
    val Unused: VulkanColorAttachmentLocation get() = VulkanColorAttachmentLocation(VK_ATTACHMENT_UNUSED)
  }
}
