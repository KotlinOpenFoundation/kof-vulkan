@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import io.github.kotlinopenfoundation.vulkan.cinterop.VkClearAttachment
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDescriptorSetLayoutBinding
import io.github.kotlinopenfoundation.vulkan.cinterop.VkExtensionProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkImageBlit
import io.github.kotlinopenfoundation.vulkan.cinterop.VkLayerProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceMemoryProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSpecializationInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSubpassDescription
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDescriptorType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageAspectFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineBindPoint
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSamplerHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.samplerHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanAttachmentIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.set
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.uuid.Uuid

class ListAndArrayStructsTest {

  private val colorAttachment = VulkanAttachmentReference(VulkanAttachmentIndex(3u), VulkanImageLayout.General)
  private val unusedAttachment = VulkanAttachmentReference(VulkanAttachmentIndex.Unused, VulkanImageLayout.Undefined)

  @Test
  fun `lists are copied with their count`() {
    val subpass = VulkanSubpassDescription(
      pipelineBindPoint = VulkanPipelineBindPoint.Graphics,
      colorAttachments = listOf(colorAttachment, unusedAttachment),
      depthStencilAttachment = colorAttachment,
      preserveAttachments = listOf(VulkanAttachmentIndex(5u), VulkanAttachmentIndex(6u)),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkSubpassDescription>()
      subpass.writeTo(native, buffer)

      assertEquals(2u, native.colorAttachmentCount)
      assertEquals(3u, native.pColorAttachments?.get(0)?.attachment)
      assertEquals(VK_ATTACHMENT_UNUSED, native.pColorAttachments?.get(1)?.attachment)
      assertEquals(3u, native.pDepthStencilAttachment?.pointed?.attachment)
      assertEquals(2u, native.preserveAttachmentCount)
      assertEquals(6u, native.pPreserveAttachments?.get(1))
    }
  }

  @Test
  fun `empty lists and missing structs are null pointers`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkSubpassDescription>()
      VulkanSubpassDescription(pipelineBindPoint = VulkanPipelineBindPoint.Graphics).writeTo(native, buffer)

      assertEquals(0u, native.inputAttachmentCount)
      assertNull(native.pInputAttachments)
      assertNull(native.pResolveAttachments)
      assertNull(native.pDepthStencilAttachment)
    }
  }

  @Test
  fun `lists with the same count must have the same size`() {
    val subpass = VulkanSubpassDescription(
      pipelineBindPoint = VulkanPipelineBindPoint.Graphics,
      colorAttachments = listOf(colorAttachment, colorAttachment),
      resolveAttachments = listOf(unusedAttachment),
    )

    val exception = assertFailsWith<IllegalArgumentException> {
      withScratchBuffer { buffer -> subpass.writeTo(buffer.alloc<VkSubpassDescription>(), buffer) }
    }
    assertEquals("VulkanSubpassDescription has 1 resolveAttachments, but 2 colorAttachments", exception.message)
  }

  @Test
  fun `the descriptor count does not need immutable samplers`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDescriptorSetLayoutBinding>()
      samplerBinding(descriptorCount = 4u, samplers = emptyList()).writeTo(native, buffer)

      assertEquals(4u, native.descriptorCount)
      assertNull(native.pImmutableSamplers)
    }
  }

  @Test
  fun `the descriptor count must match the immutable samplers`() {
    val samplers = listOf(samplerHandle(16), samplerHandle(32))

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDescriptorSetLayoutBinding>()
      samplerBinding(descriptorCount = 2u, samplers).writeTo(native, buffer)
      assertEquals(samplers[1].nativePointer, native.pImmutableSamplers?.get(1))

      val mismatch = samplerBinding(descriptorCount = 3u, samplers)
      assertFailsWith<IllegalArgumentException> { mismatch.writeTo(native, buffer) }
    }
  }

  @Test
  fun `bytes are copied and compared by content`() {
    val info = VulkanSpecializationInfo(
      mapEntries = listOf(VulkanSpecializationMapEntry(constantID = 1u, offset = 0u, size = 3u)),
      data = byteArrayOf(1, 2, 3),
    )
    assertEquals(info, info.copy(data = byteArrayOf(1, 2, 3)))
    assertEquals(info.hashCode(), info.copy(data = byteArrayOf(1, 2, 3)).hashCode())
    assertNotEquals(info, info.copy(data = byteArrayOf(1, 2, 4)))

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkSpecializationInfo>()
      info.writeTo(native, buffer)

      assertEquals(3uL, native.dataSize)
      assertContentEquals(byteArrayOf(1, 2, 3), native.pData?.readBytes(3))
      assertEquals(3uL, native.pMapEntries?.get(0)?.size)
    }
  }

  @Test
  fun `the offsets of a blit are copied in their order`() {
    val layers = VulkanImageSubresourceLayers(VulkanImageAspectFlags.Color, 0u, 0u, 1u)
    val blit = VulkanImageBlit(
      srcSubresource = layers,
      srcOffsets = VulkanBlitOffsets(start = VulkanOffset3D(1, 2, 3), end = VulkanOffset3D(4, 5, 6)),
      dstSubresource = layers,
      dstOffsets = VulkanBlitOffsets(start = VulkanOffset3D(9, 8, 7), end = VulkanOffset3D(6, 5, 4)),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkImageBlit>()
      blit.writeTo(native, buffer)

      assertEquals(4, native.srcOffsets[1].x)
      assertEquals(9, native.dstOffsets[0].x)
      assertEquals(blit, native.read())
    }
  }

  @Test
  fun `each variant of a clear value is copied`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkClearAttachment>()

      clearAttachment(VulkanClearColorValue.Float32(0.1f, 0.2f, 0.3f, 0.4f)).writeTo(native, buffer)
      assertEquals(listOf(0.1f, 0.2f, 0.3f, 0.4f), List(4) { native.clearValue.color.float32[it] })

      clearAttachment(VulkanClearColorValue.Int32(-1, 2, -3, 4)).writeTo(native, buffer)
      assertEquals(listOf(-1, 2, -3, 4), List(4) { native.clearValue.color.int32[it] })

      clearAttachment(VulkanClearColorValue.UInt32(1u, 2u, 3u, UInt.MAX_VALUE)).writeTo(native, buffer)
      assertEquals(listOf(1u, 2u, 3u, UInt.MAX_VALUE), List(4) { native.clearValue.color.uint32[it] })

      val depthStencil = VulkanClearValue.DepthStencil(VulkanClearDepthStencilValue(depth = 1f, stencil = 7u))
      VulkanClearAttachment(VulkanImageAspectFlags.Depth, VulkanAttachmentIndex(0u), depthStencil)
        .writeTo(native, buffer)
      assertEquals(1f, native.clearValue.depthStencil.depth)
      assertEquals(7u, native.clearValue.depthStencil.stencil)
    }
  }

  @Test
  fun `only the valid elements of an array are read`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPhysicalDeviceMemoryProperties>()
      native.memoryTypeCount = 2u
      native.memoryTypes[1].heapIndex = 1u
      native.memoryTypes[2].heapIndex = 9u

      val properties = native.read()

      assertEquals(listOf(0u, 1u), properties.memoryTypes.map { it.heapIndex })
      assertEquals(emptyList(), properties.memoryHeaps)
    }
  }

  @Test
  fun `text is read up to its terminating zero or the end of the array`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkExtensionProperties>()
      "VK_é".encodeToByteArray().forEachIndexed { index, byte -> native.extensionName[index] = byte }
      assertEquals("VK_é", native.read().extensionName)

      repeat(256) { native.extensionName[it] = 'a'.code.toByte() }
      native.specVersion = 0x62626262u
      assertEquals("a".repeat(256), native.read().extensionName)
    }
  }

  @Test
  fun `the version of a layer is a Vulkan version`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkLayerProperties>()
      native.specVersion = VulkanApiVersion.V1_3.vulkanValue

      assertEquals(VulkanApiVersion.V1_3, native.read().specVersion)
    }
  }

  @Test
  fun `the properties of a device are read`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPhysicalDeviceProperties>()
      native.apiVersion = VulkanApiVersion.V1_3.vulkanValue
      repeat(16) { native.pipelineCacheUUID[it] = it.toUByte() }
      native.limits.maxComputeWorkGroupCount[2] = 5u
      native.limits.maxViewportDimensions[1] = 6u
      native.limits.pointSizeRange[1] = 64f

      val properties = native.read()

      assertEquals(VulkanApiVersion.V1_3, properties.apiVersion)
      assertEquals(Uuid.parse("00010203-0405-0607-0809-0a0b0c0d0e0f"), properties.pipelineCacheUUID.value)
      assertEquals(VulkanWorkGroupDimensions(0u, 0u, 5u), properties.limits.maxComputeWorkGroupCount)
      assertEquals(VulkanExtent2D(width = 0u, height = 6u), properties.limits.maxViewportDimensions)
      assertEquals(VulkanFloatRange(0f, 64f), properties.limits.pointSizeRange)
    }
  }

  private fun clearAttachment(color: VulkanClearColorValue) = VulkanClearAttachment(
    VulkanImageAspectFlags.Color, VulkanAttachmentIndex(0u), VulkanClearValue.Color(color),
  )

  private fun samplerBinding(descriptorCount: UInt, samplers: List<VulkanSamplerHandle>) =
    VulkanDescriptorSetLayoutBinding(
      binding = 0u,
      descriptorType = VulkanDescriptorType.Sampler,
      descriptorCount = descriptorCount,
      stageFlags = VulkanShaderStageFlags.Fragment,
      immutableSamplers = samplers,
    )
}
