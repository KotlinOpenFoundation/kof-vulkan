@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_3
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUEUE_FAMILY_IGNORED
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBufferMemoryBarrier2
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkFramebufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineColorBlendStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkRenderingInputAttachmentIndexInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineStageFlags2
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.commandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.renderPassHandle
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
      dstStageMask = VulkanPipelineStageFlags2.VertexInput,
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
  fun `the attachment count does not need attachments`() {
    val createInfo = VulkanFramebufferCreateInfo(
      renderPass = renderPassHandle(16),
      attachmentCount = 3u,
      width = 1u,
      height = 1u,
      layers = 1u,
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkFramebufferCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(3u, native.attachmentCount)
      assertNull(native.pAttachments)
    }
  }

  @Test
  fun `optional numbers are null pointers if they are missing`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkRenderingInputAttachmentIndexInfo>()
      VulkanRenderingInputAttachmentIndexInfo(colorAttachmentCount = 0u, depthInputAttachmentIndex = 7u)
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
}
