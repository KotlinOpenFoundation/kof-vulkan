@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkDevice](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDevice.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after the device was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param physicalDevice The physical device that this device was created for.
 */
class VulkanDeviceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkDevice,
  val physicalDevice: VulkanPhysicalDeviceHandle,
) : VulkanObject {

  override val objectType: VulkanObjectType get() = VulkanObjectType.Device

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  override fun equals(other: Any?): Boolean =
    other is VulkanDeviceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanDeviceHandle(nativePointer=$nativePointer)"
}
