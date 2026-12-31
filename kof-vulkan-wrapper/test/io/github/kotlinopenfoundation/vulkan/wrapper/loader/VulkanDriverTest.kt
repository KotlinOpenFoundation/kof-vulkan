@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAccessFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanMemoryPropertyFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueryResultFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueryType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBindBufferMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdBeginQuery
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdEndQuery
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdFillBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdPipelineBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdResetQueryPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdUpdateBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreatePrivateDataSlot
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateQueryPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyPrivateDataSlot
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyQueryPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDeviceWaitIdle
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateDeviceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceLayerProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDeviceGroups
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkFreeMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetBufferMemoryRequirements
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceFeatures2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceMemoryProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceQueueFamilyProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceQueueFamilyProperties2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPrivateData
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetQueryPoolResults
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkMapMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkSetPrivateData
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkUnmapMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDependencyInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan12Properties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Features
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Properties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPrivateDataSlotCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanQueryPoolCreateInfo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val BUFFER_SIZE = 1024uL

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
    withInstance(VulkanApiVersion.V1_3) { instance, _ ->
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
        vkCmdFillBuffer(commandBuffer, buffer, dstOffset = 0u, size = BUFFER_SIZE - 4u, data = 1u)
        vkCmdUpdateBuffer(commandBuffer, buffer, dstOffset = BUFFER_SIZE - 4u, data = byteArrayOf(2, 0, 0, 0))
        val barrier = VulkanMemoryBarrier2(
          srcStageMask = VulkanPipelineStageFlags2.AllTransfer,
          srcAccessMask = VulkanAccessFlags2.TransferWrite,
          dstStageMask = VulkanPipelineStageFlags2.Host,
          dstAccessMask = VulkanAccessFlags2.HostRead,
        )
        vkCmdPipelineBarrier2(commandBuffer, VulkanDependencyInfo(memoryBarriers = listOf(barrier)))
      }

      val numbers = IntArray(BUFFER_SIZE.toInt() / Int.SIZE_BYTES)
      vkMapMemory(device, memory, offset = 0u, size = BUFFER_SIZE).read(numbers)
      vkUnmapMemory(device, memory)
      assertTrue(numbers.dropLast(1).all { it == 1 })
      assertEquals(2, numbers.last())

      vkDestroyCommandPool(device, commandPool)
      vkDestroyBuffer(device, buffer)
      vkFreeMemory(device, memory)
    }
  }

  @Test
  fun `a real driver returns the results of queries`() {
    val features = VulkanPhysicalDeviceVulkan13Features(synchronization2 = true)
    withDevice(VulkanApiVersion.V1_3, features) { device ->
      val createInfo = VulkanQueryPoolCreateInfo(queryType = VulkanQueryType.Occlusion, queryCount = 2u)
      val queryPool = vkCreateQueryPool(device, createInfo)
      val commandPool = vkCreateCommandPool(device, VulkanCommandPoolCreateInfo(queueFamilyIndex = queueFamily))
      submitCommands(device, commandPool) { commandBuffer ->
        vkCmdResetQueryPool(commandBuffer, queryPool, firstQuery = 0u, queryCount = 2u)
        vkCmdBeginQuery(commandBuffer, queryPool, query = 0u)
        vkCmdEndQuery(commandBuffer, queryPool, query = 0u)
      }

      val results = vkGetQueryPoolResults(
        device,
        queryPool,
        firstQuery = 0u,
        queryCount = 2u,
        dataSize = 32u,
        stride = 16u,
        flags = VulkanQueryResultFlags.Result64 + VulkanQueryResultFlags.WithAvailability,
      )

      // the second query was never used, so only the first one has a result, which is no samples
      val numbers = results.toULongArray()
      assertEquals(0u, numbers[0])
      assertTrue(numbers[1] != 0uL)
      assertEquals(0u, numbers[3])

      vkDestroyCommandPool(device, commandPool)
      vkDestroyQueryPool(device, queryPool)
    }
  }

  private fun allocateMemory(device: VulkanDeviceHandle, buffer: VulkanBufferHandle): VulkanDeviceMemoryHandle {
    val requirements = vkGetBufferMemoryRequirements(device, buffer)
    assertTrue(requirements.size >= BUFFER_SIZE)

    val hostAccess = VulkanMemoryPropertyFlags.HostVisible + VulkanMemoryPropertyFlags.HostCoherent
    val memoryTypes = vkGetPhysicalDeviceMemoryProperties(device.physicalDevice).memoryTypes
    val memoryType = memoryTypes.indices.first { index ->
      requirements.memoryTypeBits and (1u shl index) != 0u && hostAccess in memoryTypes[index].propertyFlags
    }
    val memory = vkAllocateMemory(device, VulkanMemoryAllocateInfo(requirements.size, memoryType.toUInt()))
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
}
