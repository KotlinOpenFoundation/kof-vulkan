@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferLevel
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanInstanceCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateCommandBuffers
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBeginCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEndCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceQueue
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetFenceStatus
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkQueueSubmit2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandPoolHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanApplicationInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferBeginInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfoExtension
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanFenceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSubmitInfo2
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import kotlin.test.assertEquals

/** Set to fail instead of skipping the tests on a machine without a Vulkan driver. */
private const val REQUIRE_VULKAN = "KOF_REQUIRE_VULKAN"

private const val ONE_SECOND = 1_000_000_000uL

/** The only queue family that the devices of the tests use; the first one supports graphics on common drivers. */
val queueFamily: VulkanQueueFamilyIndex get() = VulkanQueueFamilyIndex(0u)

/** Records and submits commands, and waits for them; needs a device with the feature `synchronization2`. */
fun submitCommands(
  device: VulkanDeviceHandle,
  commandPool: VulkanCommandPoolHandle,
  record: (VulkanCommandBufferHandle) -> Unit,
) {
  val allocateInfo = VulkanCommandBufferAllocateInfo(commandPool, VulkanCommandBufferLevel.Primary, 1u)
  val commandBuffer = vkAllocateCommandBuffers(device, allocateInfo).single()
  vkBeginCommandBuffer(commandBuffer, VulkanCommandBufferBeginInfo())
  record(commandBuffer)
  vkEndCommandBuffer(commandBuffer)

  val fence = vkCreateFence(device, VulkanFenceCreateInfo())
  assertEquals(VulkanResult.NotReady, vkGetFenceStatus(device, fence))
  assertEquals(VulkanResult.Timeout, vkWaitForFences(device, listOf(fence), waitAll = true, timeout = 0u))

  val queue = vkGetDeviceQueue(device, queueFamily, queueIndex = 0u)
  val submit = VulkanSubmitInfo2(commandBufferInfos = listOf(VulkanCommandBufferSubmitInfo(commandBuffer)))
  vkQueueSubmit2(queue, listOf(submit), fence)
  assertEquals(VulkanResult.Success, vkWaitForFences(device, listOf(fence), waitAll = true, timeout = ONE_SECOND))
  vkDestroyFence(device, fence)
}

/** Runs the [test] with a device, or skips it if there is none with this version. */
fun withDevice(
  apiVersion: VulkanApiVersion,
  vararg features: VulkanDeviceCreateInfoExtension,
  test: (VulkanDeviceHandle) -> Unit,
) = withInstance(apiVersion) { instance ->
  val physicalDevice = vkEnumeratePhysicalDevices(instance).firstOrNull { it.apiVersion >= apiVersion }
    ?: return@withInstance skip("no physical device for Vulkan $apiVersion")

  val queue = VulkanDeviceQueueCreateInfo(queueFamilyIndex = queueFamily, queuePriorities = listOf(1f))
  val createInfo = VulkanDeviceCreateInfo(queueCreateInfos = listOf(queue), next = features.asList())
  val device = vkCreateDevice(physicalDevice, createInfo)
  try {
    test(device)
  } finally {
    vkDestroyDevice(device)
  }
}

/** Runs the [test] with the driver of the machine, or skips it if there is none. */
fun withInstance(apiVersion: VulkanApiVersion, test: (VulkanInstanceHandle) -> Unit) {
  val loader = try {
    VulkanLoader.open()
  } catch (exception: VulkanLoaderNotFoundException) {
    return skip(exception.message)
  }
  val instance = try {
    vkCreateInstance(loader, instanceCreateInfo(loader, apiVersion))
  } catch (exception: VulkanException) {
    if (exception.result != VulkanResult.ErrorIncompatibleDriver) throw exception
    return skip("no driver for Vulkan $apiVersion")
  }
  try {
    test(instance)
  } finally {
    vkDestroyInstance(instance)
  }
}

/** Also lists drivers such as MoltenVK, if the loader supports it. */
private fun instanceCreateInfo(loader: VulkanLoader, apiVersion: VulkanApiVersion): VulkanInstanceCreateInfo {
  val createInfo = VulkanInstanceCreateInfo(applicationInfo = VulkanApplicationInfo(apiVersion = apiVersion))
  val extensionNames = vkEnumerateInstanceExtensionProperties(loader).map { it.extensionName }
  if (VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME !in extensionNames) return createInfo

  return createInfo.copy(
    flags = VulkanInstanceCreateFlags.EnumeratePortability,
    enabledExtensionNames = listOf(VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME),
  )
}

private fun skip(reason: String?) {
  check(getenv(REQUIRE_VULKAN)?.toKString().isNullOrEmpty()) { "$REQUIRE_VULKAN is set, but there is $reason" }
  println("Skipped the test with a Vulkan driver: $reason")
}
