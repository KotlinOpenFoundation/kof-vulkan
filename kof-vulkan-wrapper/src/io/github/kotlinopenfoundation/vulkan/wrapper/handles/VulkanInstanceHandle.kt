@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkInstance](https://registry.khronos.org/vulkan/specs/latest/man/html/VkInstance.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after the instance was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 */
class VulkanInstanceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkInstance,
) : VulkanObject {

  override val objectType: VulkanObjectType get() = VulkanObjectType.Instance

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  override fun equals(other: Any?): Boolean =
    other is VulkanInstanceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanInstanceHandle(nativePointer=$nativePointer)"
}
