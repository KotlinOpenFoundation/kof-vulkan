@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkEnumerateDeviceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_MAX_EXTENSION_NAME_SIZE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkExtensionProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDevice
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.allocateList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.readList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.readString
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value

// What decides which functions of a physical device are available, so its handle cannot be used to read it

/** Returns the Vulkan version of the driver for this device. */
internal fun readSupportedVersion(device: VkPhysicalDevice, instance: VulkanInstanceHandle): VulkanApiVersion {
  val vkGetPhysicalDeviceProperties: PFN_vkGetPhysicalDeviceProperties =
    requiredFunction(instance, "vkGetPhysicalDeviceProperties").reinterpret()

  return withScratchBuffer { scratch ->
    val properties = scratch.alloc<VkPhysicalDeviceProperties>()
    vkGetPhysicalDeviceProperties(device, properties.ptr)
    VulkanApiVersion(properties.apiVersion)
  }
}

/** Returns the names of the extensions that can be enabled for this device. */
internal fun readSupportedExtensions(device: VkPhysicalDevice, instance: VulkanInstanceHandle): Set<String> {
  val functionName = "vkEnumerateDeviceExtensionProperties"
  val vkEnumerateDeviceExtensionProperties: PFN_vkEnumerateDeviceExtensionProperties =
    requiredFunction(instance, functionName).reinterpret()

  while (true) {
    val names = withScratchBuffer { scratch ->
      val count = scratch.alloc<UIntVar>()
      checkResult(functionName, vkEnumerateDeviceExtensionProperties(device, null, count.ptr, null))

      val properties = scratch.allocateList<VkExtensionProperties>(count.value)
      val result = vkEnumerateDeviceExtensionProperties(device, null, count.ptr, properties)
      // the number of extensions can grow between the calls
      if (result == VK_INCOMPLETE) return@withScratchBuffer null

      checkResult(functionName, result)
      properties.readList(count.value) { array, index ->
        array[index].extensionName.readString(VK_MAX_EXTENSION_NAME_SIZE.toInt())
      }
    }
    if (names != null) return names.toSet()
  }
}

private fun requiredFunction(instance: VulkanInstanceHandle, functionName: String): CPointer<CFunction<() -> Unit>> =
  checkNotNull(instance.functionAddress(functionName)) { "$instance has no function $functionName" }

private fun checkResult(functionName: String, result: Int) {
  if (result != VK_SUCCESS) throw VulkanException(functionName, VulkanResult(result))
}
