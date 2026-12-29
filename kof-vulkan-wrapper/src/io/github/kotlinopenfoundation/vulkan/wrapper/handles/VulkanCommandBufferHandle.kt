@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkCommandBuffer](https://registry.khronos.org/vulkan/specs/latest/man/html/VkCommandBuffer.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after the command buffer was freed, or its command pool or device was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param device The device that this command buffer was allocated from.
 */
class VulkanCommandBufferHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkCommandBuffer,
  val device: VulkanDeviceHandle,
) : VulkanObject {

  override val objectType: VulkanObjectType get() = VulkanObjectType.CommandBuffer

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  override fun equals(other: Any?): Boolean =
    other is VulkanCommandBufferHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanCommandBufferHandle(nativePointer=$nativePointer)"
}
