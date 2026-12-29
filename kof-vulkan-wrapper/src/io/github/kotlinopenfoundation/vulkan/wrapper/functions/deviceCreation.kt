@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkCreateDevice`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCreateDevice.html).
 *
 * The extensions in [createInfo] and the version of the physical device
 * decide which functions can be called with the device.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory],
 * [VulkanResult.ErrorInitializationFailed], [VulkanResult.ErrorExtensionNotPresent],
 * [VulkanResult.ErrorFeatureNotPresent], [VulkanResult.ErrorTooManyObjects] or [VulkanResult.ErrorDeviceLost]
 * @since Vulkan 1.0
 */
fun vkCreateDevice(
  physicalDevice: VulkanPhysicalDeviceHandle,
  createInfo: VulkanDeviceCreateInfo,
): VulkanDeviceHandle {
  val functions = physicalDevice.functions
  val function = functions.vkCreateDevice ?: functions.source.notAvailable("vkCreateDevice")
  return withScratchBuffer { scratch ->
    val nativeCreateInfo = scratch.writeVariable<VkDeviceCreateInfo> { createInfo.writeTo(it, scratch) }
    val nativeDevice = scratch.alloc<VkDeviceVar>()
    checkResult(
      "vkCreateDevice",
      function(physicalDevice.nativePointer, nativeCreateInfo, null, nativeDevice.ptr),
    )
    VulkanDeviceHandle(
      checkNotNull(nativeDevice.value) { "vkCreateDevice returned no device" },
      physicalDevice,
      createInfo.enabledExtensionNames,
    )
  }
}
