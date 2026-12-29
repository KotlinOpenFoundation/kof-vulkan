@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceVar
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceVar
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanApplicationInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Set to fail instead of skipping the tests on a machine without a Vulkan driver. */
private const val REQUIRE_VULKAN = "KOF_REQUIRE_VULKAN"

/** Uses the driver of the machine, and is skipped if there is none. */
class VulkanDriverTest {

  @Test
  fun `the functions of the requested version are loaded from a real driver`() {
    withDevice(VulkanApiVersion.V1_1) { device ->
      assertEquals(VulkanApiVersion.V1_1, device.physicalDevice.apiVersion)
      assertNotNull(device.functions.vkCmdDraw)
      assertTrue(device.supportsFunction("vkTrimCommandPool"))
      assertFalse(device.supportsFunction("vkCreateRenderPass2"))
      assertTrue(device.physicalDevice.supportsFunction("vkGetPhysicalDeviceProperties2"))

      val waitIdle = assertNotNull(device.functions.vkDeviceWaitIdle)
      assertEquals(VK_SUCCESS, waitIdle(device.nativePointer))
    }
  }

  private fun withDevice(apiVersion: VulkanApiVersion, test: (VulkanDeviceHandle) -> Unit) = withInstance(apiVersion) {
    val physicalDevice = firstPhysicalDevice(it) ?: return@withInstance skip("no physical device")
    val device = createDevice(physicalDevice)
    try {
      test(device)
    } finally {
      assertNotNull(device.functions.vkDestroyDevice)(device.nativePointer, null)
    }
  }

  private fun withInstance(apiVersion: VulkanApiVersion, test: (VulkanInstanceHandle) -> Unit) {
    val loader = try {
      VulkanLoader.open()
    } catch (exception: VulkanLoaderNotFoundException) {
      return skip(exception.message)
    }
    val instance = createInstance(loader, apiVersion) ?: return skip("no driver for Vulkan $apiVersion")
    try {
      test(instance)
    } finally {
      assertNotNull(instance.functions.vkDestroyInstance)(instance.nativePointer, null)
    }
  }

  private fun skip(reason: String?) {
    check(getenv(REQUIRE_VULKAN)?.toKString().isNullOrEmpty()) { "$REQUIRE_VULKAN is set, but there is $reason" }
    println("Skipped the test with a Vulkan driver: $reason")
  }

  private fun createInstance(loader: VulkanLoader, apiVersion: VulkanApiVersion) = withScratchBuffer { scratch ->
    val createInfo = scratch.alloc<VkInstanceCreateInfo>()
    VulkanInstanceCreateInfo(applicationInfo = VulkanApplicationInfo(apiVersion = apiVersion))
      .writeTo(createInfo, scratch)
    val instance = scratch.alloc<VkInstanceVar>()

    val result = assertNotNull(loader.functions.vkCreateInstance)(createInfo.ptr, null, instance.ptr)
    if (result != VK_SUCCESS) return@withScratchBuffer null
    VulkanInstanceHandle(assertNotNull(instance.value), loader, apiVersion, enabledExtensions = emptyList())
  }

  private fun firstPhysicalDevice(instance: VulkanInstanceHandle) = withScratchBuffer { scratch ->
    val count = scratch.alloc<UIntVar>()
    count.value = 1u
    val device = scratch.alloc<VkPhysicalDeviceVar>()

    val vkEnumeratePhysicalDevices = assertNotNull(instance.functions.vkEnumeratePhysicalDevices)
    // the result says that there are more devices, and without any the pointer stays null
    val _ = vkEnumeratePhysicalDevices(instance.nativePointer, count.ptr, device.ptr)
    device.value?.let { VulkanPhysicalDeviceHandle(it, instance) }
  }

  private fun createDevice(physicalDevice: VulkanPhysicalDeviceHandle) = withScratchBuffer { scratch ->
    val queue = VulkanDeviceQueueCreateInfo(queueFamilyIndex = VulkanQueueFamilyIndex(0u), queuePriorities = listOf(1f))
    val createInfo = scratch.alloc<VkDeviceCreateInfo>()
    VulkanDeviceCreateInfo(queueCreateInfos = listOf(queue)).writeTo(createInfo, scratch)
    val device = scratch.alloc<VkDeviceVar>()

    val vkCreateDevice = assertNotNull(physicalDevice.functions.vkCreateDevice)
    assertEquals(VK_SUCCESS, vkCreateDevice(physicalDevice.nativePointer, createInfo.ptr, null, device.ptr))
    VulkanDeviceHandle(assertNotNull(device.value), physicalDevice, enabledExtensions = emptyList())
  }
}
