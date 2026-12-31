@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceGroupProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get

/**
 * The Vulkan struct `VkPhysicalDeviceGroupProperties`, which is only returned by Vulkan.
 *
 * @param physicalDevices The devices of the group, which one logical device can use together.
 * @param subsetAllocation Whether memory can be allocated on only some of the devices.
 * @since Vulkan 1.1
 */
data class VulkanPhysicalDeviceGroupProperties(
  val physicalDevices: List<VulkanPhysicalDeviceHandle>,
  val subsetAllocation: Boolean,
)

/** Prepares a zeroed struct for being filled by Vulkan. */
@VulkanModuleApi
fun VkPhysicalDeviceGroupProperties.prepareForReading() {
  sType = VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES
}

/** Reads the struct that Vulkan returned for the [instance], which the handles of the devices need. */
@VulkanModuleApi
fun VkPhysicalDeviceGroupProperties.read(instance: VulkanInstanceHandle): VulkanPhysicalDeviceGroupProperties {
  val devices = List(physicalDeviceCount.toInt()) { index ->
    val pointer = checkNotNull(physicalDevices[index]) { "Vulkan returned a group without its device $index" }
    VulkanPhysicalDeviceHandle(pointer, instance)
  }
  return VulkanPhysicalDeviceGroupProperties(devices, subsetAllocation = subsetAllocation != 0u)
}
