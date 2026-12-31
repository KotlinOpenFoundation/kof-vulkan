@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkAcquireNextImage2KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkAcquireNextImageKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetDeviceGroupPresentCapabilitiesKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPhysicalDeviceSurfaceSupportKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkQueuePresentKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_DEVICE_LOST
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_FULL_SCREEN_EXCLUSIVE_MODE_LOST_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_DATE_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_HOST_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_SURFACE_LOST_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_NOT_READY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_ACQUIRE_NEXT_IMAGE_INFO_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEVICE_GROUP_PRESENT_CAPABILITIES_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PRESENT_INFO_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUBOPTIMAL_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_THREAD_IDLE_KHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_TIMEOUT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_TRUE
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_SURFACE_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_SWAPCHAIN_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorOutOfDate
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorSurfaceLost
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.Suboptimal
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDeviceGroupPresentModeFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSurfaceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSwapchainHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.fenceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.queueHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.semaphoreHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanAcquireNextImageInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPresentInfo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.set
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What the C functions below return and get, as they cannot have a state of their own. */
private object SwapchainDriver {
  var result = VK_SUCCESS
  var swapchainResults = emptyList<Int>()
  var arguments = emptyList<Long>()
}

private val acquireNextImage: PFN_vkAcquireNextImageKHR = staticCFunction {
    _, swapchain, timeout, semaphore, fence, index ->
  SwapchainDriver.arguments = listOf(swapchain.toLong(), timeout.toLong(), semaphore.toLong(), fence.toLong())
  checkNotNull(index).pointed.value = 2u
  SwapchainDriver.result
}

private val acquireNextImage2: PFN_vkAcquireNextImage2KHR = staticCFunction { _, acquireInfo, index ->
  val info = checkNotNull(acquireInfo).pointed
  check(info.sType == VK_STRUCTURE_TYPE_ACQUIRE_NEXT_IMAGE_INFO_KHR)
  SwapchainDriver.arguments =
    listOf(info.swapchain.toLong(), info.timeout.toLong(), info.semaphore.toLong(), info.fence.toLong())
  checkNotNull(index).pointed.value = info.deviceMask
  SwapchainDriver.result
}

private val queuePresent: PFN_vkQueuePresentKHR = staticCFunction { queue, presentInfo ->
  val info = checkNotNull(presentInfo).pointed
  check(info.sType == VK_STRUCTURE_TYPE_PRESENT_INFO_KHR)
  val swapchains = List(info.swapchainCount.toInt()) { index ->
    checkNotNull(info.pSwapchains)[index].toLong() to checkNotNull(info.pImageIndices)[index].toLong()
  }
  SwapchainDriver.arguments = listOf(queue.toLong()) + swapchains.flatMap { it.toList() }
  SwapchainDriver.swapchainResults.forEachIndexed { index, result -> checkNotNull(info.pResults)[index] = result }
  SwapchainDriver.result
}

private val presentCapabilities: PFN_vkGetDeviceGroupPresentCapabilitiesKHR = staticCFunction { _, capabilities ->
  val native = checkNotNull(capabilities).pointed
  check(native.sType == VK_STRUCTURE_TYPE_DEVICE_GROUP_PRESENT_CAPABILITIES_KHR)
  native.presentMask[0] = 1u
  native.presentMask[31] = 3u
  native.modes = VulkanDeviceGroupPresentModeFlags.Local.vulkanValue
  VK_SUCCESS
}

private val surfaceSupport: PFN_vkGetPhysicalDeviceSurfaceSupportKHR = staticCFunction {
    _, family, surface, supported ->
  SwapchainDriver.arguments = listOf(family.toLong(), surface.toLong())
  checkNotNull(supported).pointed.value = VK_TRUE
  VK_SUCCESS
}

class SwapchainFunctionsTest {

  private val instance = instanceHandle(1, enabledExtensions = listOf(VK_KHR_SURFACE_EXTENSION_NAME))
  private val device = deviceHandle(3, instance, listOf(VK_KHR_SWAPCHAIN_EXTENSION_NAME))
  private val queue = queueHandle(4, device)
  private val swapchain = swapchainHandle(5)

  @BeforeTest
  fun resetDriver() {
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf(
      "vkAcquireNextImageKHR" to acquireNextImage,
      "vkAcquireNextImage2KHR" to acquireNextImage2,
      "vkQueuePresentKHR" to queuePresent,
      "vkGetDeviceGroupPresentCapabilitiesKHR" to presentCapabilities,
      "vkGetPhysicalDeviceSurfaceSupportKHR" to surfaceSupport,
    )
    SwapchainDriver.result = VK_SUCCESS
    SwapchainDriver.swapchainResults = emptyList()
    SwapchainDriver.arguments = emptyList()
  }

  @AfterTest
  fun resetFake() = FakeVulkan.reset()

  @Test
  fun `an acquired image has its index`() {
    val result = vkAcquireNextImageKHR(device, swapchain, timeout = 7u, semaphoreHandle(8), fenceHandle(9))

    assertEquals(VulkanAcquireNextImageResult.Acquired(imageIndex = 2u, isSuboptimal = false), result)
    assertEquals(listOf(5L, 7L, 8L, 9L), SwapchainDriver.arguments)
  }

  @Test
  fun `an image of a suboptimal swapchain can be used`() {
    SwapchainDriver.result = VK_SUBOPTIMAL_KHR

    assertEquals(VulkanAcquireNextImageResult.Acquired(imageIndex = 2u, isSuboptimal = true), acquire())
  }

  @Test
  fun `results without an image are not errors`() {
    val resultsByCode = mapOf(
      VK_ERROR_OUT_OF_DATE_KHR to VulkanAcquireNextImageResult.OutOfDate,
      VK_TIMEOUT to VulkanAcquireNextImageResult.Timeout,
      VK_NOT_READY to VulkanAcquireNextImageResult.NotReady,
    )

    val results = resultsByCode.keys.associateWith { code ->
      SwapchainDriver.result = code
      acquire()
    }

    assertEquals<Map<Int, VulkanAcquireNextImageResult>>(resultsByCode, results)
  }

  @Test
  fun `an error while acquiring an image is thrown`() {
    SwapchainDriver.result = VK_ERROR_SURFACE_LOST_KHR

    val exception = assertFailsWith<VulkanException> { acquire() }

    assertEquals("vkAcquireNextImageKHR", exception.functionName)
    assertEquals(VulkanResult.ErrorSurfaceLost, exception.result)
  }

  @Test
  fun `an unknown success code is not taken for an image`() {
    SwapchainDriver.result = VK_THREAD_IDLE_KHR

    val exception = assertFailsWith<VulkanException> { acquire() }

    assertEquals(VK_THREAD_IDLE_KHR, exception.result.vulkanValue)
  }

  @Test
  fun `an image is acquired with a struct`() {
    val acquireInfo = VulkanAcquireNextImageInfo(swapchain, timeout = 7u, fence = fenceHandle(9), deviceMask = 1u)

    val result = vkAcquireNextImage2KHR(device, acquireInfo)

    assertEquals(VulkanAcquireNextImageResult.Acquired(imageIndex = 1u, isSuboptimal = false), result)
    assertEquals(listOf(5L, 7L, 0L, 9L), SwapchainDriver.arguments)
  }

  @Test
  fun `each swapchain has its own result`() {
    SwapchainDriver.result = VK_ERROR_OUT_OF_DATE_KHR
    SwapchainDriver.swapchainResults = listOf(VK_SUCCESS, VK_ERROR_OUT_OF_DATE_KHR, VK_SUBOPTIMAL_KHR)

    val results = vkQueuePresentKHR(
      queue,
      VulkanPresentInfo(
        swapchains = listOf(swapchain, swapchainHandle(6), swapchainHandle(7)),
        imageIndices = listOf(0u, 1u, 2u),
      ),
    )

    assertEquals(listOf(VulkanResult.Success, VulkanResult.ErrorOutOfDate, VulkanResult.Suboptimal), results)
    assertEquals(listOf(4L, 5L, 0L, 6L, 1L, 7L, 2L), SwapchainDriver.arguments)
  }

  @Test
  fun `an error that extensions add for a swapchain is its result`() {
    SwapchainDriver.result = VK_ERROR_FULL_SCREEN_EXCLUSIVE_MODE_LOST_EXT
    SwapchainDriver.swapchainResults = listOf(VK_ERROR_FULL_SCREEN_EXCLUSIVE_MODE_LOST_EXT)

    assertEquals(SwapchainDriver.swapchainResults, present().map { it.vulkanValue })
  }

  @Test
  fun `a lost device is thrown also if it is the result of a swapchain`() {
    SwapchainDriver.result = VK_ERROR_DEVICE_LOST
    SwapchainDriver.swapchainResults = listOf(VK_ERROR_DEVICE_LOST)

    val exception = assertFailsWith<VulkanException> { present() }

    assertEquals("vkQueuePresentKHR", exception.functionName)
    assertEquals(VulkanResult.ErrorDeviceLost, exception.result)
  }

  @Test
  fun `a lost device is thrown also if it is only the result of a swapchain`() {
    SwapchainDriver.swapchainResults = listOf(VK_ERROR_OUT_OF_DATE_KHR, VK_ERROR_DEVICE_LOST)
    val presentInfo = VulkanPresentInfo(swapchains = listOf(swapchain, swapchain), imageIndices = listOf(0u, 0u))

    listOf(VK_ERROR_OUT_OF_DATE_KHR, VK_SUBOPTIMAL_KHR).forEach { result ->
      SwapchainDriver.result = result

      val exception = assertFailsWith<VulkanException> { vkQueuePresentKHR(queue, presentInfo) }

      assertEquals(VulkanResult.ErrorDeviceLost, exception.result)
    }
  }

  @Test
  fun `a lost device is thrown rather than a lack of memory`() {
    SwapchainDriver.result = VK_ERROR_OUT_OF_HOST_MEMORY
    SwapchainDriver.swapchainResults = listOf(VK_ERROR_OUT_OF_HOST_MEMORY, VK_ERROR_DEVICE_LOST)
    val presentInfo = VulkanPresentInfo(swapchains = listOf(swapchain, swapchain), imageIndices = listOf(0u, 0u))

    val exception = assertFailsWith<VulkanException> { vkQueuePresentKHR(queue, presentInfo) }

    assertEquals(VulkanResult.ErrorDeviceLost, exception.result)
  }

  @Test
  fun `an error that no swapchain has is thrown`() {
    SwapchainDriver.result = VK_ERROR_OUT_OF_DATE_KHR
    SwapchainDriver.swapchainResults = listOf(VK_SUCCESS)

    val exception = assertFailsWith<VulkanException> { present() }

    assertEquals(VulkanResult.ErrorOutOfDate, exception.result)
  }

  @Test
  fun `each swapchain needs an image index`() {
    val presentInfo = VulkanPresentInfo(swapchains = listOf(swapchain), imageIndices = emptyList())

    val failure = assertFailsWith<IllegalArgumentException> { vkQueuePresentKHR(queue, presentInfo) }

    assertContains(failure.message.orEmpty(), "0 imageIndices, but 1 swapchains")
    assertEquals(emptyList(), SwapchainDriver.arguments)
  }

  @Test
  fun `the present capabilities have a mask for each possible device`() {
    val capabilities = vkGetDeviceGroupPresentCapabilitiesKHR(device)

    assertEquals(listOf(1u) + List(30) { 0u } + 3u, capabilities.presentMask)
    assertEquals(VulkanDeviceGroupPresentModeFlags.Local, capabilities.modes)
  }

  @Test
  fun `the support for a surface belongs to a queue family`() {
    val surface = VulkanSurfaceHandle(checkNotNull(6L.toCPointer()))

    assertEquals(true, vkGetPhysicalDeviceSurfaceSupportKHR(device.physicalDevice, VulkanQueueFamilyIndex(1u), surface))
    assertEquals(listOf(1L, 6L), SwapchainDriver.arguments)
  }

  @Test
  fun `a function needs the extension of the device`() {
    val failure = assertFailsWith<IllegalStateException> {
      val _ = vkAcquireNextImageKHR(deviceHandle(3, instance), swapchain, timeout = 0u, fence = fenceHandle(9))
    }

    assertContains(failure.message.orEmpty(), "enable VK_KHR_swapchain")
  }

  private fun acquire() = vkAcquireNextImageKHR(device, swapchain, timeout = 0u, fence = fenceHandle(9))

  private fun present() =
    vkQueuePresentKHR(queue, VulkanPresentInfo(swapchains = listOf(swapchain), imageIndices = listOf(0u)))

  private fun swapchainHandle(address: Long) = VulkanSwapchainHandle(checkNotNull(address.toCPointer()))
}
