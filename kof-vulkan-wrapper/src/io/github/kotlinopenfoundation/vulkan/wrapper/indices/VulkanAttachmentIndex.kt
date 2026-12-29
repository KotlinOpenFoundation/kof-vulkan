package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The index of an attachment of a render pass.
 *
 * @param vulkanValue The number in the C structs.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanAttachmentIndex(val vulkanValue: UInt) {

  /** Returns the number, or the name of the constant. */
  override fun toString(): String = if (vulkanValue == VK_ATTACHMENT_UNUSED) "Unused" else vulkanValue.toString()

  companion object {
    /** `VK_ATTACHMENT_UNUSED`: The attachment is not used. */
    val Unused: VulkanAttachmentIndex get() = VulkanAttachmentIndex(VK_ATTACHMENT_UNUSED)
  }
}
