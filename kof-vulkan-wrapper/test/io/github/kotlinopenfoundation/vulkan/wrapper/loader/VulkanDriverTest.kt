@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAccessFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferLevel
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateCommandBuffers
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBeginCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBindBufferMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdFillBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdPipelineBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreatePrivateDataSlot
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyPrivateDataSlot
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDeviceWaitIdle
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEndCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateDeviceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceLayerProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDeviceGroups
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkFreeMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetBufferMemoryRequirements
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceQueue
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetFenceStatus
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceFeatures2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceMemoryProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceQueueFamilyProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceQueueFamilyProperties2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPrivateData
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkQueueSubmit2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkSetPrivateData
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandPoolHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanApplicationInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferBeginInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDependencyInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfoExtension
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanFenceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan12Properties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Features
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Properties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPrivateDataSlotCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSubmitInfo2
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Set to fail instead of skipping the tests on a machine without a Vulkan driver. */
private const val REQUIRE_VULKAN = "KOF_REQUIRE_VULKAN"

private const val BUFFER_SIZE = 1024uL

private const val ONE_SECOND = 1_000_000_000uL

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

      vkDeviceWaitIdle(device)
    }
  }

  @Test
  fun `a real driver describes itself`() {
    withInstance(VulkanApiVersion.V1_3) { instance ->
      assertTrue(vkEnumerateInstanceVersion(instance.loader) >= VulkanApiVersion.V1_0)
      assertTrue(vkEnumerateInstanceExtensionProperties(instance.loader).any { it.extensionName == "VK_KHR_surface" })
      val _ = vkEnumerateInstanceLayerProperties(instance.loader)

      val physicalDevices = vkEnumeratePhysicalDevices(instance)
      val groups = vkEnumeratePhysicalDeviceGroups(instance)
      assertEquals(physicalDevices.toSet(), groups.flatMap { it.physicalDevices }.toSet())
      physicalDevices.filter { it.apiVersion >= VulkanApiVersion.V1_3 }.forEach(::checkProperties)
    }
  }

  private fun checkProperties(physicalDevice: VulkanPhysicalDeviceHandle) {
    val properties = vkGetPhysicalDeviceProperties(physicalDevice)
    val chained = vkGetPhysicalDeviceProperties2(
      physicalDevice,
      VulkanPhysicalDeviceVulkan12Properties,
      VulkanPhysicalDeviceVulkan13Properties,
    )
    assertEquals(properties, chained.properties)
    assertTrue(chained[VulkanPhysicalDeviceVulkan12Properties].driverName.isNotEmpty())
    assertTrue(chained[VulkanPhysicalDeviceVulkan13Properties].maxSubgroupSize > 0u)

    val features = vkGetPhysicalDeviceFeatures2(physicalDevice, VulkanPhysicalDeviceVulkan13Features)
    assertTrue(features[VulkanPhysicalDeviceVulkan13Features].synchronization2)

    val families = vkGetPhysicalDeviceQueueFamilyProperties(physicalDevice)
    assertTrue(families.isNotEmpty())
    assertEquals(
      families,
      vkGetPhysicalDeviceQueueFamilyProperties2(physicalDevice).map { it.queueFamilyProperties },
    )
    assertTrue(vkGetPhysicalDeviceMemoryProperties(physicalDevice).memoryTypes.isNotEmpty())
    assertTrue(vkEnumerateDeviceExtensionProperties(physicalDevice).isNotEmpty())
  }

  @Test
  fun `a real driver executes commands`() {
    val features = VulkanPhysicalDeviceVulkan13Features(synchronization2 = true, privateData = true)
    withDevice(VulkanApiVersion.V1_3, features) { device ->
      val buffer = vkCreateBuffer(
        device,
        VulkanBufferCreateInfo(
          size = BUFFER_SIZE,
          usage = VulkanBufferUsageFlags.VertexBuffer + VulkanBufferUsageFlags.TransferDst,
          sharingMode = VulkanSharingMode.Exclusive,
        ),
      )
      val memory = allocateMemory(device, buffer)
      checkPrivateData(device, buffer)

      val commandPool = vkCreateCommandPool(device, VulkanCommandPoolCreateInfo(queueFamilyIndex = queueFamily))
      submitCommands(device, commandPool) { commandBuffer ->
        vkCmdFillBuffer(commandBuffer, buffer, dstOffset = 0u, size = BUFFER_SIZE, data = 1u)
        val barrier = VulkanMemoryBarrier2(
          srcStageMask = VulkanPipelineStageFlags2.AllTransfer,
          srcAccessMask = VulkanAccessFlags2.TransferWrite,
          dstStageMask = VulkanPipelineStageFlags2.AllCommands,
          dstAccessMask = VulkanAccessFlags2.MemoryRead,
        )
        vkCmdPipelineBarrier2(commandBuffer, VulkanDependencyInfo(memoryBarriers = listOf(barrier)))
      }

      vkDestroyCommandPool(device, commandPool)
      vkDestroyBuffer(device, buffer)
      vkFreeMemory(device, memory)
    }
  }

  private val queueFamily = VulkanQueueFamilyIndex(0u)

  private fun allocateMemory(device: VulkanDeviceHandle, buffer: VulkanBufferHandle): VulkanDeviceMemoryHandle {
    val requirements = vkGetBufferMemoryRequirements(device, buffer)
    assertTrue(requirements.size >= BUFFER_SIZE)

    val memory = vkAllocateMemory(
      device,
      VulkanMemoryAllocateInfo(
        allocationSize = requirements.size,
        memoryTypeIndex = requirements.memoryTypeBits.countTrailingZeroBits().toUInt(),
      ),
    )
    vkBindBufferMemory(device, buffer, memory, memoryOffset = 0u)
    return memory
  }

  private fun checkPrivateData(device: VulkanDeviceHandle, buffer: VulkanBufferHandle) {
    val slot = vkCreatePrivateDataSlot(device, VulkanPrivateDataSlotCreateInfo())
    assertEquals(0u, vkGetPrivateData(device, buffer, slot))

    vkSetPrivateData(device, buffer, slot, 42u)
    assertEquals(42u, vkGetPrivateData(device, buffer, slot))
    vkDestroyPrivateDataSlot(device, slot)
  }

  private fun submitCommands(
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

  private fun withDevice(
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

  private fun withInstance(apiVersion: VulkanApiVersion, test: (VulkanInstanceHandle) -> Unit) {
    val loader = try {
      VulkanLoader.open()
    } catch (exception: VulkanLoaderNotFoundException) {
      return skip(exception.message)
    }
    val createInfo = VulkanInstanceCreateInfo(applicationInfo = VulkanApplicationInfo(apiVersion = apiVersion))
    val instance = try {
      vkCreateInstance(loader, createInfo)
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

  private fun skip(reason: String?) {
    check(getenv(REQUIRE_VULKAN)?.toKString().isNullOrEmpty()) { "$REQUIRE_VULKAN is set, but there is $reason" }
    println("Skipped the test with a Vulkan driver: $reason")
  }
}
