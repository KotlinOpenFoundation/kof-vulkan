package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_SWAPCHAIN_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.PresentSrc
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAccessFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAttachmentLoadOp
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAttachmentStoreOp
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanColorComponentFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferLevel
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandPoolCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCompositeAlphaFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDynamicState
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFenceCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFormat
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFrontFace
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageAspectFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageViewType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineBindPoint
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPolygonMode
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPresentMode
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPrimitiveTopology
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueueFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSampleCountFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanAcquireNextImageResult
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAcquireNextImageKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateCommandBuffers
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBeginCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdBeginRendering
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdBindPipeline
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdDraw
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdEndRendering
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdPipelineBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdSetScissor
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdSetViewport
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateGraphicsPipelines
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateImageView
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreatePipelineLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateSemaphore
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateShaderModule
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateSwapchainKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyCommandPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyImageView
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyPipeline
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyPipelineLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroySemaphore
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyShaderModule
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroySwapchainKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDeviceWaitIdle
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEndCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceQueue
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceQueueFamilyProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceSurfaceCapabilitiesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceSurfaceFormatsKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceSurfaceSupportKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetSwapchainImagesKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkQueuePresentKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkQueueSubmit2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkResetFences
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanFenceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanImageHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanImageViewHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanQueueHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSemaphoreHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSurfaceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSwapchainHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanSubpassIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.skip
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.withInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanClearColorValue
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanClearValue
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferBeginInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDependencyInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanExtent2D
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanFenceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanImageMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanImageSubresourceRange
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanImageViewCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanOffset2D
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Features
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineColorBlendAttachmentState
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineColorBlendStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineDynamicStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineInputAssemblyStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineLayoutCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineMultisampleStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineRasterizationStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineRenderingCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineShaderStageCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineVertexInputStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineViewportStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPresentInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanRect2D
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanRenderingAttachmentInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanRenderingInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSemaphoreCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSemaphoreSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSubmitInfo2
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSurfaceFormat
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSwapchainCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanViewport

private const val FRAMES_IN_FLIGHT = 2
private const val ONE_SECOND = 1_000_000_000uL

/**
 * A minimal renderer, which draws a red triangle on a green background and presents it.
 *
 * @param physicalDevice Has to support Vulkan 1.3 and presenting to the [surface] with the [queueFamily].
 */
internal class TriangleRenderer(
  private val physicalDevice: VulkanPhysicalDeviceHandle,
  private val queueFamily: VulkanQueueFamilyIndex,
  val surface: VulkanSurfaceHandle,
) : AutoCloseable {

  val device: VulkanDeviceHandle = createDevice()
  val queue: VulkanQueueHandle = vkGetDeviceQueue(device, queueFamily, queueIndex = 0u)
  val surfaceFormat: VulkanSurfaceFormat = vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface)
    .firstOrNull { it.format == VulkanFormat.B8G8R8A8Unorm || it.format == VulkanFormat.R8G8B8A8Unorm }
    .let { checkNotNull(it) { "The surface has no format with 8 bits for each channel" } }

  private val pipelineLayout = vkCreatePipelineLayout(device, VulkanPipelineLayoutCreateInfo())
  private val pipeline = createPipeline()
  private val commandPool = vkCreateCommandPool(
    device,
    VulkanCommandPoolCreateInfo(
      flags = VulkanCommandPoolCreateFlags.ResetCommandBuffer,
      queueFamilyIndex = queueFamily,
    ),
  )
  private val frames = vkAllocateCommandBuffers(
    device,
    VulkanCommandBufferAllocateInfo(commandPool, VulkanCommandBufferLevel.Primary, FRAMES_IN_FLIGHT.toUInt()),
  ).map { Frame(device, it) }

  private var frameCount = 0

  var swapchain: Swapchain = createSwapchain(oldSwapchain = null)
    private set

  /**
   * Draws the next frame and presents it.
   *
   * @param draw Records the commands inside of the rendering, with the pipeline of the triangle.
   * @param finish Records what follows the rendering; the image has to have the layout `PresentSrc` afterwards.
   */
  fun renderFrame(
    draw: (VulkanCommandBufferHandle) -> Unit = { vkCmdDraw(it, 3u, 1u, 0u, 0u) },
    finish: (VulkanCommandBufferHandle, VulkanImageHandle) -> Unit = ::prepareForPresenting,
  ): List<VulkanResult> {
    val frame = frames[frameCount++ % FRAMES_IN_FLIGHT]
    waitFor(frame.isFinished)

    val acquired = vkAcquireNextImageKHR(device, swapchain.handle, ONE_SECOND, frame.isImageAvailable)
    check(acquired is VulkanAcquireNextImageResult.Acquired) { "No image is available for a frame: $acquired" }
    val image = swapchain.images[acquired.imageIndex.toInt()]

    vkResetFences(device, listOf(frame.isFinished))
    vkBeginCommandBuffer(
      frame.commandBuffer,
      VulkanCommandBufferBeginInfo(flags = VulkanCommandBufferUsageFlags.OneTimeSubmit),
    )
    recordTriangle(frame.commandBuffer, image, draw)
    finish(frame.commandBuffer, image.handle)
    vkEndCommandBuffer(frame.commandBuffer)

    submit(frame, image)
    return vkQueuePresentKHR(
      queue,
      VulkanPresentInfo(
        waitSemaphores = listOf(image.isRendered),
        swapchains = listOf(swapchain.handle),
        imageIndices = listOf(acquired.imageIndex),
      ),
    )
  }

  /** Replaces the swapchain, as an application does when the size of the window changed. */
  fun replaceSwapchain() {
    vkDeviceWaitIdle(device)
    val oldSwapchain = swapchain
    swapchain = createSwapchain(oldSwapchain.handle)
    destroy(oldSwapchain)
  }

  override fun close() {
    vkDeviceWaitIdle(device)
    destroy(swapchain)
    frames.forEach {
      vkDestroySemaphore(device, it.isImageAvailable)
      vkDestroyFence(device, it.isFinished)
    }
    vkDestroyCommandPool(device, commandPool)
    vkDestroyPipeline(device, pipeline)
    vkDestroyPipelineLayout(device, pipelineLayout)
    vkDestroyDevice(device)
  }

  private fun createDevice(): VulkanDeviceHandle = vkCreateDevice(
    physicalDevice,
    VulkanDeviceCreateInfo(
      queueCreateInfos =
        listOf(VulkanDeviceQueueCreateInfo(queueFamilyIndex = queueFamily, queuePriorities = listOf(1f))),
      enabledExtensionNames = listOf(VK_KHR_SWAPCHAIN_EXTENSION_NAME),
      next = listOf(VulkanPhysicalDeviceVulkan13Features(synchronization2 = true, dynamicRendering = true)),
    ),
  )

  private fun createSwapchain(oldSwapchain: VulkanSwapchainHandle?): Swapchain {
    val capabilities = vkGetPhysicalDeviceSurfaceCapabilitiesKHR(physicalDevice, surface)
    val extent =
      if (capabilities.currentExtent.width == UInt.MAX_VALUE) VulkanExtent2D(256u, 256u) else capabilities.currentExtent
    // zero means that there is no maximum
    val maxImageCount = capabilities.maxImageCount.takeIf { it > 0u } ?: UInt.MAX_VALUE
    val handle = vkCreateSwapchainKHR(
      device,
      VulkanSwapchainCreateInfo(
        surface = surface,
        minImageCount = minOf(capabilities.minImageCount + 1u, maxImageCount),
        imageFormat = surfaceFormat.format,
        imageColorSpace = surfaceFormat.colorSpace,
        imageExtent = extent,
        imageArrayLayers = 1u,
        imageUsage = VulkanImageUsageFlags.ColorAttachment + VulkanImageUsageFlags.TransferSrc,
        imageSharingMode = VulkanSharingMode.Exclusive,
        preTransform = capabilities.currentTransform,
        compositeAlpha = VulkanCompositeAlphaFlags.Opaque,
        presentMode = VulkanPresentMode.Fifo,
        clipped = true,
        oldSwapchain = oldSwapchain,
      ),
    )
    val images = vkGetSwapchainImagesKHR(device, handle).map { image ->
      SwapchainImage(image, createView(image), vkCreateSemaphore(device, VulkanSemaphoreCreateInfo()))
    }
    return Swapchain(handle, extent, images)
  }

  private fun createView(image: VulkanImageHandle) = vkCreateImageView(
    device,
    VulkanImageViewCreateInfo(
      image = image,
      viewType = VulkanImageViewType.Type2D,
      format = surfaceFormat.format,
      subresourceRange = colorRange,
    ),
  )

  private fun destroy(swapchain: Swapchain) {
    swapchain.images.forEach {
      vkDestroyImageView(device, it.view)
      vkDestroySemaphore(device, it.isRendered)
    }
    vkDestroySwapchainKHR(device, swapchain.handle)
  }

  private fun createPipeline(): VulkanPipelineHandle {
    val vertexModule = vkCreateShaderModule(device, triangleVertexShader)
    val fragmentModule = vkCreateShaderModule(device, redFragmentShader)
    val createInfo = VulkanGraphicsPipelineCreateInfo(
      stages = listOf(
        VulkanPipelineShaderStageCreateInfo(
          stage = VulkanShaderStageFlags.Vertex,
          module = vertexModule,
          name = "main",
        ),
        VulkanPipelineShaderStageCreateInfo(
          stage = VulkanShaderStageFlags.Fragment,
          module = fragmentModule,
          name = "main",
        ),
      ),
      vertexInputState = VulkanPipelineVertexInputStateCreateInfo(),
      inputAssemblyState =
        VulkanPipelineInputAssemblyStateCreateInfo(topology = VulkanPrimitiveTopology.TriangleList),
      viewportState = VulkanPipelineViewportStateCreateInfo(viewportCount = 1u, scissorCount = 1u),
      rasterizationState = VulkanPipelineRasterizationStateCreateInfo(
        polygonMode = VulkanPolygonMode.Fill,
        frontFace = VulkanFrontFace.CounterClockwise,
      ),
      multisampleState =
        VulkanPipelineMultisampleStateCreateInfo(rasterizationSamples = VulkanSampleCountFlags.Count1),
      colorBlendState = VulkanPipelineColorBlendStateCreateInfo(
        attachments = listOf(VulkanPipelineColorBlendAttachmentState(colorWriteMask = allChannels)),
      ),
      dynamicState = VulkanPipelineDynamicStateCreateInfo(
        dynamicStates = listOf(VulkanDynamicState.Viewport, VulkanDynamicState.Scissor),
      ),
      layout = pipelineLayout,
      subpass = VulkanSubpassIndex(0u),
      next = listOf(VulkanPipelineRenderingCreateInfo(colorAttachmentFormats = listOf(surfaceFormat.format))),
    )
    val pipeline = vkCreateGraphicsPipelines(device, createInfos = listOf(createInfo)).single()
    vkDestroyShaderModule(device, vertexModule)
    vkDestroyShaderModule(device, fragmentModule)
    return pipeline
  }

  private fun recordTriangle(
    commandBuffer: VulkanCommandBufferHandle,
    image: SwapchainImage,
    draw: (VulkanCommandBufferHandle) -> Unit,
  ) {
    val barrier = VulkanImageMemoryBarrier2(
      // the submission waits for the image in this stage
      srcStageMask = VulkanPipelineStageFlags2.ColorAttachmentOutput,
      srcAccessMask = VulkanAccessFlags2.None,
      dstStageMask = VulkanPipelineStageFlags2.ColorAttachmentOutput,
      dstAccessMask = VulkanAccessFlags2.ColorAttachmentWrite,
      oldLayout = VulkanImageLayout.Undefined,
      newLayout = VulkanImageLayout.ColorAttachmentOptimal,
      image = image.handle,
      subresourceRange = colorRange,
    )
    vkCmdPipelineBarrier2(commandBuffer, VulkanDependencyInfo(imageMemoryBarriers = listOf(barrier)))

    val area = VulkanRect2D(VulkanOffset2D(0, 0), swapchain.extent)
    val attachment = VulkanRenderingAttachmentInfo(
      imageView = image.view,
      imageLayout = VulkanImageLayout.ColorAttachmentOptimal,
      loadOp = VulkanAttachmentLoadOp.Clear,
      storeOp = VulkanAttachmentStoreOp.Store,
      clearValue = VulkanClearValue.Color(VulkanClearColorValue.Float32(0f, 1f, 0f, 1f)),
    )
    vkCmdBeginRendering(
      commandBuffer,
      VulkanRenderingInfo(renderArea = area, layerCount = 1u, colorAttachments = listOf(attachment)),
    )
    vkCmdBindPipeline(commandBuffer, VulkanPipelineBindPoint.Graphics, pipeline)
    val viewport =
      VulkanViewport(0f, 0f, swapchain.extent.width.toFloat(), swapchain.extent.height.toFloat(), 0f, 1f)
    vkCmdSetViewport(commandBuffer, 0u, listOf(viewport))
    vkCmdSetScissor(commandBuffer, 0u, listOf(area))
    draw(commandBuffer)
    vkCmdEndRendering(commandBuffer)
  }

  private fun submit(frame: Frame, image: SwapchainImage) {
    val imageAvailable = VulkanSemaphoreSubmitInfo(
      semaphore = frame.isImageAvailable,
      value = 0u,
      stageMask = VulkanPipelineStageFlags2.ColorAttachmentOutput,
    )
    val rendered = VulkanSemaphoreSubmitInfo(
      semaphore = image.isRendered,
      value = 0u,
      stageMask = VulkanPipelineStageFlags2.AllCommands,
    )
    val submit = VulkanSubmitInfo2(
      waitSemaphoreInfos = listOf(imageAvailable),
      commandBufferInfos = listOf(VulkanCommandBufferSubmitInfo(frame.commandBuffer)),
      signalSemaphoreInfos = listOf(rendered),
    )
    vkQueueSubmit2(queue, listOf(submit), frame.isFinished)
  }

  private fun waitFor(fence: VulkanFenceHandle) {
    val result = vkWaitForFences(device, listOf(fence), waitAll = true, timeout = ONE_SECOND)
    check(result == VulkanResult.Success) { "A frame did not finish within a second: $result" }
  }

  private class Frame(device: VulkanDeviceHandle, val commandBuffer: VulkanCommandBufferHandle) {
    val isImageAvailable = vkCreateSemaphore(device, VulkanSemaphoreCreateInfo())
    val isFinished = vkCreateFence(device, VulkanFenceCreateInfo(flags = VulkanFenceCreateFlags.Signaled))
  }

  /** The [images] in the order of their indices. */
  class Swapchain(val handle: VulkanSwapchainHandle, val extent: VulkanExtent2D, val images: List<SwapchainImage>)

  /** The semaphore belongs to the image, as only acquiring the image again shows that presenting it has finished. */
  class SwapchainImage(
    val handle: VulkanImageHandle,
    val view: VulkanImageViewHandle,
    val isRendered: VulkanSemaphoreHandle,
  )
}

internal val colorRange = VulkanImageSubresourceRange(
  aspectMask = VulkanImageAspectFlags.Color,
  baseMipLevel = 0u,
  levelCount = 1u,
  baseArrayLayer = 0u,
  layerCount = 1u,
)

private val allChannels = VulkanColorComponentFlags.R + VulkanColorComponentFlags.G +
  VulkanColorComponentFlags.B + VulkanColorComponentFlags.A

private fun prepareForPresenting(commandBuffer: VulkanCommandBufferHandle, image: VulkanImageHandle) {
  val barrier = VulkanImageMemoryBarrier2(
    srcStageMask = VulkanPipelineStageFlags2.ColorAttachmentOutput,
    srcAccessMask = VulkanAccessFlags2.ColorAttachmentWrite,
    // the semaphore makes the image visible for presenting
    dstStageMask = VulkanPipelineStageFlags2.None,
    dstAccessMask = VulkanAccessFlags2.None,
    oldLayout = VulkanImageLayout.ColorAttachmentOptimal,
    newLayout = VulkanImageLayout.PresentSrc,
    image = image,
    subresourceRange = colorRange,
  )
  vkCmdPipelineBarrier2(commandBuffer, VulkanDependencyInfo(imageMemoryBarriers = listOf(barrier)))
}

/** Runs the [test] with a renderer for a surface that nobody sees, or skips it if no device supports that. */
internal fun withRenderer(test: (TriangleRenderer) -> Unit) =
  withInstance(VulkanApiVersion.V1_3, surfaceExtensions) { instance, _ ->
    withSurface(instance) { surface ->
      val (physicalDevice, queueFamily) = presentingQueueFamily(instance, surface)
        ?: return@withSurface skip("no physical device for Vulkan 1.3 that can present")
      TriangleRenderer(physicalDevice, queueFamily, surface).use(test)
    }
  }

private fun presentingQueueFamily(
  instance: VulkanInstanceHandle,
  surface: VulkanSurfaceHandle,
): Pair<VulkanPhysicalDeviceHandle, VulkanQueueFamilyIndex>? =
  vkEnumeratePhysicalDevices(instance).filter { it.apiVersion >= VulkanApiVersion.V1_3 }
    .firstNotNullOfOrNull { physicalDevice ->
      val families = vkGetPhysicalDeviceQueueFamilyProperties(physicalDevice).withIndex()
        .filter { (_, family) -> VulkanQueueFlags.Graphics in family.queueFlags }
        .map { VulkanQueueFamilyIndex(it.index.toUInt()) }
      families.find { vkGetPhysicalDeviceSurfaceSupportKHR(physicalDevice, it, surface) }?.let { physicalDevice to it }
    }
