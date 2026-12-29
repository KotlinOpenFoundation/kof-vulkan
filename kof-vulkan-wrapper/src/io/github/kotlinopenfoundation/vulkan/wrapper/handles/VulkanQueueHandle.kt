@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkQueue
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkQueue](https://registry.khronos.org/vulkan/specs/latest/man/html/VkQueue.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after its device was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param device The device that this queue belongs to.
 */
class VulkanQueueHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkQueue,
  val device: VulkanDeviceHandle,
) : VulkanObject {

  override val objectType: VulkanObjectType get() = VulkanObjectType.Queue

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  override fun equals(other: Any?): Boolean =
    other is VulkanQueueHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanQueueHandle(nativePointer=$nativePointer)"
}
