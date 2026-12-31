@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_3
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUEUE_FAMILY_IGNORED
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBufferMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkFramebufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineColorBlendStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineLayoutCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkRenderingAttachmentLocationInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkRenderingInputAttachmentIndexInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSemaphoreSubmitInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanAccessFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFramebufferCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanImageViewHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.commandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.descriptorSetLayoutHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.imageViewHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.renderPassHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.semaphoreHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanColorAttachmentLocation
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanInputAttachmentIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class InputStructsTest {

  @Test
  fun `text and lists of text are C strings`() {
    val createInfo = VulkanInstanceCreateInfo(
      applicationInfo = VulkanApplicationInfo(applicationName = "Kotlín", apiVersion = VulkanApiVersion.V1_3),
      enabledExtensionNames = listOf("VK_KHR_surface", ""),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkInstanceCreateInfo>()
      createInfo.writeTo(native, buffer)

      val application = native.pApplicationInfo?.pointed
      assertEquals("Kotlín", application?.pApplicationName?.toKString())
      assertNull(application?.pEngineName)
      assertEquals(VK_API_VERSION_1_3, application?.apiVersion)
      assertEquals(2u, native.enabledExtensionCount)
      assertEquals("VK_KHR_surface", native.ppEnabledExtensionNames?.get(0)?.toKString())
      assertEquals("", native.ppEnabledExtensionNames?.get(1)?.toKString())
      assertEquals(0u, native.enabledLayerCount)
      assertNull(native.ppEnabledLayerNames)
    }
  }

  @Test
  fun `text with a zero character is rejected`() {
    val createInfo = VulkanInstanceCreateInfo(enabledLayerNames = listOf("VK_LAYER\u0000_other"))

    assertFailsWith<IllegalArgumentException> {
      withScratchBuffer { buffer -> createInfo.writeTo(buffer.alloc<VkInstanceCreateInfo>(), buffer) }
    }
  }

  @Test
  fun `the queue count is the number of priorities`() {
    val createInfo = VulkanDeviceQueueCreateInfo(
      queueFamilyIndex = VulkanQueueFamilyIndex(2u),
      queuePriorities = listOf(1f, 0.5f),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDeviceQueueCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(2u, native.queueFamilyIndex)
      assertEquals(2u, native.queueCount)
      assertEquals(0.5f, native.pQueuePriorities?.get(1))
    }
  }

  @Test
  fun `a barrier does not transfer the ownership by default`() {
    val barrier = VulkanBufferMemoryBarrier2(
      srcStageMask = VulkanPipelineStageFlags2.Copy,
      srcAccessMask = VulkanAccessFlags2.None,
      dstStageMask = VulkanPipelineStageFlags2.VertexInput,
      dstAccessMask = VulkanAccessFlags2.None,
      buffer = bufferHandle(16),
      offset = 0u,
      size = 64u,
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkBufferMemoryBarrier2>()
      barrier.writeTo(native, buffer)

      assertEquals(VulkanPipelineStageFlags2.Copy.vulkanValue, native.srcStageMask)
      assertEquals(VK_QUEUE_FAMILY_IGNORED, native.srcQueueFamilyIndex)
      assertEquals(VK_QUEUE_FAMILY_IGNORED, native.dstQueueFamilyIndex)
    }
  }

  @Test
  fun `command buffers are passed as pointers`() {
    val commandBuffer = commandBufferHandle(16, deviceHandle(8))

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkSubmitInfo>()
      VulkanSubmitInfo(commandBuffers = listOf(commandBuffer)).writeTo(native, buffer)

      assertEquals(1u, native.commandBufferCount)
      assertEquals(commandBuffer.nativePointer, native.pCommandBuffers?.get(0))
    }
  }

  @Test
  fun `the attachment count of an imageless framebuffer does not need attachments`() {
    val createInfo = framebuffer(VulkanFramebufferCreateFlags.Imageless, attachmentCount = 3u)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkFramebufferCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(3u, native.attachmentCount)
      assertNull(native.pAttachments)
    }
  }

  @Test
  fun `a framebuffer with images needs all of its attachments`() {
    val flags = VulkanFramebufferCreateFlags.None

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkFramebufferCreateInfo>()

      framebuffer(flags, attachmentCount = 1u, listOf(imageViewHandle(32))).writeTo(native, buffer)
      assertEquals(imageViewHandle(32).nativePointer, native.pAttachments?.get(0))
      framebuffer(flags, attachmentCount = 0u).writeTo(native, buffer)
      assertNull(native.pAttachments)

      assertFailsWith<IllegalArgumentException> { framebuffer(flags, attachmentCount = 2u).writeTo(native, buffer) }
      assertFailsWith<IllegalArgumentException> {
        framebuffer(flags, attachmentCount = 2u, listOf(imageViewHandle(32))).writeTo(native, buffer)
      }
    }
  }

  @Test
  fun `a set of a pipeline layout can have no layout`() {
    val createInfo = VulkanPipelineLayoutCreateInfo(setLayouts = listOf(descriptorSetLayoutHandle(16), null))

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPipelineLayoutCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(2u, native.setLayoutCount)
      assertEquals(descriptorSetLayoutHandle(16).nativePointer, native.pSetLayouts?.get(0))
      assertNull(native.pSetLayouts?.get(1))
    }
  }

  @Test
  fun `the value of a semaphore is passed to Vulkan`() {
    val submitInfo =
      VulkanSemaphoreSubmitInfo(semaphoreHandle(16), value = 7u, stageMask = VulkanPipelineStageFlags2.Copy)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkSemaphoreSubmitInfo>()
      submitInfo.writeTo(native, buffer)

      assertEquals(7uL, native.value)
    }
  }

  @Test
  fun `color attachments can have no location`() {
    val locations = listOf(VulkanColorAttachmentLocation(1u), VulkanColorAttachmentLocation.Unused)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkRenderingAttachmentLocationInfo>()
      VulkanRenderingAttachmentLocationInfo(colorAttachmentCount = 2u, colorAttachmentLocations = locations)
        .writeTo(native, buffer)

      assertEquals(listOf(1u, VK_ATTACHMENT_UNUSED), List(2) { native.pColorAttachmentLocations?.get(it) })
    }
  }

  @Test
  fun `optional numbers are null pointers if they are missing`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkRenderingInputAttachmentIndexInfo>()
      val depthIndex = VulkanInputAttachmentIndex(7u)
      VulkanRenderingInputAttachmentIndexInfo(colorAttachmentCount = 0u, depthInputAttachmentIndex = depthIndex)
        .writeTo(native, buffer)

      assertEquals(7u, native.pDepthInputAttachmentIndex?.pointed?.value)
      assertNull(native.pStencilInputAttachmentIndex)
    }
  }

  @Test
  fun `blend constants are copied in their order`() {
    val state = VulkanPipelineColorBlendStateCreateInfo(blendConstants = VulkanBlendConstants(0.1f, 0.2f, 0.3f, 0.4f))

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPipelineColorBlendStateCreateInfo>()
      state.writeTo(native, buffer)

      assertEquals(listOf(0.1f, 0.2f, 0.3f, 0.4f), List(4) { native.blendConstants[it] })
    }
  }

  private fun framebuffer(
    flags: VulkanFramebufferCreateFlags,
    attachmentCount: UInt,
    attachments: List<VulkanImageViewHandle> = emptyList(),
  ) = VulkanFramebufferCreateInfo(
    flags = flags,
    renderPass = renderPassHandle(16),
    attachmentCount = attachmentCount,
    attachments = attachments,
    width = 1u,
    height = 1u,
    layers = 1u,
  )
}
