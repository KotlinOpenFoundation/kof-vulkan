@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceGroupProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceGroupProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.prepareForReading
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.read
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke

/**
 * The Vulkan function `vkEnumeratePhysicalDeviceGroups`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkEnumeratePhysicalDeviceGroups.html).
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.ErrorInitializationFailed]
 * @since Vulkan 1.1
 */
fun vkEnumeratePhysicalDeviceGroups(
  instance: VulkanInstanceHandle,
): List<VulkanPhysicalDeviceGroupProperties> {
  val functions = instance.functions
  val function = functions.vkEnumeratePhysicalDeviceGroups
    ?: functions.source.notAvailable("vkEnumeratePhysicalDeviceGroups")
  return enumerate<VkPhysicalDeviceGroupProperties, _>(
    "vkEnumeratePhysicalDeviceGroups",
    call = { count, elements -> function(instance.nativePointer, count, elements) },
    prepare = { element, _ -> element.prepareForReading() },
    read = { it.read(instance) },
  )
}
