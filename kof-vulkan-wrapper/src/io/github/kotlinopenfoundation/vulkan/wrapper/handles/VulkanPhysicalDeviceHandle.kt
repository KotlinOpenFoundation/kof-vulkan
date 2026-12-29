@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkPhysicalDevice](https://registry.khronos.org/vulkan/specs/latest/man/html/VkPhysicalDevice.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after its instance was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param instance The instance that returned this physical device.
 */
class VulkanPhysicalDeviceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkPhysicalDevice,
  val instance: VulkanInstanceHandle,
) : VulkanObject {

  override val objectType: VulkanObjectType get() = VulkanObjectType.PhysicalDevice

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  override fun equals(other: Any?): Boolean =
    other is VulkanPhysicalDeviceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanPhysicalDeviceHandle(nativePointer=$nativePointer)"
}
