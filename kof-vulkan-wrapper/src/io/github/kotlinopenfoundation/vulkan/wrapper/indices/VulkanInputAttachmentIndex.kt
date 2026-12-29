package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * The index by which a fragment shader reads an input attachment: its decoration `InputAttachmentIndex`.
 *
 * @param vulkanValue The number in the C structs.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanInputAttachmentIndex(val vulkanValue: UInt) {

  /** Returns the number, or the name of the constant. */
  override fun toString(): String = if (vulkanValue == VK_ATTACHMENT_UNUSED) "Unused" else vulkanValue.toString()

  companion object {
    /** `VK_ATTACHMENT_UNUSED`: The attachment is not read as an input attachment. */
    val Unused: VulkanInputAttachmentIndex get() = VulkanInputAttachmentIndex(VK_ATTACHMENT_UNUSED)
  }
}
