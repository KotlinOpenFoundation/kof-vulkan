package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.PresentSrc
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAccessFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDeviceGroupPresentModeFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFormat
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageAspectFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanMemoryPropertyFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPhysicalDeviceType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPresentMode
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanAcquireNextImageResult
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAcquireNextImage2KHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAcquireNextImageKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBindBufferMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdCopyImageToBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdPipelineBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDeviceWaitIdle
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkFreeMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetBufferMemoryRequirements
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceGroupPresentCapabilitiesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceGroupSurfacePresentModesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceMemoryProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDevicePresentRectanglesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceSurfacePresentModesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkMapMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkUnmapMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanFenceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanImageHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanAcquireNextImageInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferImageCopy
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDependencyInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanExtent2D
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanExtent3D
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanFenceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanImageMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanImageSubresourceLayers
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanOffset3D
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val BYTES_PER_PIXEL = 4

private const val ONE_SECOND = 1_000_000_000uL

private val green = listOf(0, 255, 0, 255)

/** Calls the functions for swapchains with a real driver, if the machine has one. */
class SwapchainDriverTest {

  @Test
  fun `a triangle is rendered and presented`() = withRenderer { renderer ->
    val extent = renderer.swapchain.extent
    val pixels = PixelBuffer(renderer.device, extent)
    val isBlueFirst = renderer.surfaceFormat.format == VulkanFormat.B8G8R8A8Unorm
    val red = if (isBlueFirst) listOf(0, 0, 255, 255) else listOf(255, 0, 0, 255)

    // more frames than images, so that images are used again
    repeat(renderer.swapchain.images.size * 2) { assertPresented(renderer.renderFrame()) }
    assertPresented(renderer.renderFrame(finish = pixels::copyFrom))
    vkDeviceWaitIdle(renderer.device)

    assertEquals(red, pixels.read(x = extent.width / 8u, y = extent.height / 8u))
    assertEquals(green, pixels.read(x = extent.width * 7u / 8u, y = extent.height * 7u / 8u))
    pixels.close()
  }

  @Test
  fun `a swapchain can be replaced`() = withRenderer { renderer ->
    assertPresented(renderer.renderFrame())

    renderer.replaceSwapchain()

    assertPresented(renderer.renderFrame())
  }

  @Test
  fun `an image is not available if the application has all of them`() = withRenderer { renderer ->
    val device = renderer.device
    // it reads a null pointer instead of returning that there is no image
    if (isMesaOnWindows(device.physicalDevice)) return@withRenderer println("Skipped the test, as Mesa would crash")
    val swapchain = renderer.swapchain
    val fences = List(swapchain.images.size + 1) { vkCreateFence(device, VulkanFenceCreateInfo()) }

    val results = fences.map { vkAcquireNextImageKHR(device, swapchain.handle, timeout = 0u, fence = it) }

    val acquired = results.filterIsInstance<VulkanAcquireNextImageResult.Acquired>()
    val signaledFences = fences.zip(results).filter { (_, result) -> result in acquired }.map { (fence, _) -> fence }
    assertEquals(VulkanAcquireNextImageResult.NotReady, results.last())
    assertEquals(acquired.size, acquired.map { it.imageIndex }.toSet().size)
    waitFor(device, signaledFences)
    fences.forEach { vkDestroyFence(device, it) }
  }

  @Test
  fun `an image is acquired for a group of devices`() = withRenderer { renderer ->
    val device = renderer.device
    val fence = vkCreateFence(device, VulkanFenceCreateInfo())
    val acquireInfo = VulkanAcquireNextImageInfo(
      swapchain = renderer.swapchain.handle,
      timeout = ONE_SECOND,
      fence = fence,
      deviceMask = 1u,
    )

    val result = vkAcquireNextImage2KHR(device, acquireInfo)

    assertIs<VulkanAcquireNextImageResult.Acquired>(result)
    waitFor(device, listOf(fence))
    vkDestroyFence(device, fence)
  }

  @Test
  fun `a device supports presenting to a surface`() = withRenderer { renderer ->
    val physicalDevice = renderer.device.physicalDevice

    assertContains(vkGetPhysicalDeviceSurfacePresentModesKHR(physicalDevice, renderer.surface), VulkanPresentMode.Fifo)
    val capabilities = vkGetDeviceGroupPresentCapabilitiesKHR(renderer.device)
    assertEquals(1u, capabilities.presentMask.first())
    assertTrue(VulkanDeviceGroupPresentModeFlags.Local in capabilities.modes)
    assertTrue(
      VulkanDeviceGroupPresentModeFlags.Local in
        vkGetDeviceGroupSurfacePresentModesKHR(renderer.device, renderer.surface),
    )
    vkGetPhysicalDevicePresentRectanglesKHR(physicalDevice, renderer.surface)
      .forEach { assertTrue(it.extent.width > 0u) }
  }

  @OptIn(ExperimentalNativeApi::class)
  private fun isMesaOnWindows(physicalDevice: VulkanPhysicalDeviceHandle): Boolean =
    Platform.osFamily == OsFamily.WINDOWS &&
      vkGetPhysicalDeviceProperties(physicalDevice).deviceType == VulkanPhysicalDeviceType.Cpu

  private fun waitFor(device: VulkanDeviceHandle, fences: List<VulkanFenceHandle>) =
    assertEquals(VulkanResult.Success, vkWaitForFences(device, fences, waitAll = true, timeout = ONE_SECOND))

  private fun assertPresented(results: List<VulkanResult>) = assertEquals(listOf(VulkanResult.Success), results)
}

/** Memory for the pixels of an image with the size [extent]. */
private class PixelBuffer(private val device: VulkanDeviceHandle, private val extent: VulkanExtent2D) : AutoCloseable {

  private val size = extent.width.toULong() * extent.height * BYTES_PER_PIXEL.toULong()
  private val buffer = vkCreateBuffer(
    device,
    VulkanBufferCreateInfo(
      size = size,
      usage = VulkanBufferUsageFlags.TransferDst,
      sharingMode = VulkanSharingMode.Exclusive,
    ),
  )
  private val memory = allocateMemory()
  private val mappedMemory = vkMapMemory(device, memory, offset = 0u, size = size)

  /** Copies the rendered image, and prepares it for being presented. */
  fun copyFrom(commandBuffer: VulkanCommandBufferHandle, image: VulkanImageHandle) {
    val afterRendering = VulkanImageMemoryBarrier2(
      srcStageMask = VulkanPipelineStageFlags2.ColorAttachmentOutput,
      srcAccessMask = VulkanAccessFlags2.ColorAttachmentWrite,
      dstStageMask = VulkanPipelineStageFlags2.Copy,
      dstAccessMask = VulkanAccessFlags2.TransferRead,
      oldLayout = VulkanImageLayout.ColorAttachmentOptimal,
      newLayout = VulkanImageLayout.TransferSrcOptimal,
      image = image,
      subresourceRange = colorRange,
    )
    vkCmdPipelineBarrier2(commandBuffer, VulkanDependencyInfo(imageMemoryBarriers = listOf(afterRendering)))

    val region = VulkanBufferImageCopy(
      bufferOffset = 0u,
      imageSubresource = VulkanImageSubresourceLayers(VulkanImageAspectFlags.Color, 0u, 0u, 1u),
      imageOffset = VulkanOffset3D(0, 0, 0),
      imageExtent = VulkanExtent3D(extent.width, extent.height, 1u),
    )
    vkCmdCopyImageToBuffer(commandBuffer, image, VulkanImageLayout.TransferSrcOptimal, buffer, listOf(region))

    val beforePresenting = afterRendering.copy(
      srcStageMask = VulkanPipelineStageFlags2.Copy,
      srcAccessMask = VulkanAccessFlags2.None,
      dstStageMask = VulkanPipelineStageFlags2.None,
      dstAccessMask = VulkanAccessFlags2.None,
      oldLayout = VulkanImageLayout.TransferSrcOptimal,
      newLayout = VulkanImageLayout.PresentSrc,
    )
    val pixelsWritten = VulkanMemoryBarrier2(
      srcStageMask = VulkanPipelineStageFlags2.Copy,
      srcAccessMask = VulkanAccessFlags2.TransferWrite,
      dstStageMask = VulkanPipelineStageFlags2.Host,
      dstAccessMask = VulkanAccessFlags2.HostRead,
    )
    vkCmdPipelineBarrier2(
      commandBuffer,
      VulkanDependencyInfo(
        memoryBarriers = listOf(pixelsWritten),
        imageMemoryBarriers = listOf(beforePresenting),
      ),
    )
  }

  /** Returns the channels of a pixel in the order of the format. */
  fun read(x: UInt, y: UInt): List<Int> {
    val pixel = ByteArray(BYTES_PER_PIXEL)
    mappedMemory.read(pixel, offset = (y.toULong() * extent.width + x) * BYTES_PER_PIXEL.toULong())
    return pixel.map { it.toUByte().toInt() }
  }

  override fun close() {
    vkUnmapMemory(device, memory)
    vkDestroyBuffer(device, buffer)
    vkFreeMemory(device, memory)
  }

  private fun allocateMemory(): VulkanDeviceMemoryHandle {
    val requirements = vkGetBufferMemoryRequirements(device, buffer)
    val needed = VulkanMemoryPropertyFlags.HostVisible + VulkanMemoryPropertyFlags.HostCoherent
    val typeIndex = vkGetPhysicalDeviceMemoryProperties(device.physicalDevice).memoryTypes.withIndex()
      .first { (index, type) -> requirements.memoryTypeBits shr index and 1u == 1u && needed in type.propertyFlags }
      .index
    val memory = vkAllocateMemory(device, VulkanMemoryAllocateInfo(requirements.size, typeIndex.toUInt()))
    vkBindBufferMemory(device, buffer, memory, memoryOffset = 0u)
    return memory
  }
}
