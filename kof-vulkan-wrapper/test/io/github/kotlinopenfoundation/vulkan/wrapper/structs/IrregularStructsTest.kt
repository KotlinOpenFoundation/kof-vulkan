@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_LAYOUT_GENERAL
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET_INLINE_UNIFORM_BLOCK
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.cinterop.VkGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkMemoryToImageCopy
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceGroupProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceHostImageCopyProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceProperties2
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineMultisampleStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPushDescriptorSetInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkShaderModuleCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkWriteDescriptorSet
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDescriptorType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageAspectFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSampleCountFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferViewHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.descriptorSetHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.samplerHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanSubpassIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.toCPointer
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IrregularStructsTest {

  @Test
  fun `writing image descriptors sets only the images`() {
    val write = VulkanWriteDescriptorSet.Images(
      dstSet = descriptorSetHandle(16),
      dstBinding = 1u,
      dstArrayElement = 2u,
      descriptorType = VulkanDescriptorType.Sampler,
      imageInfos = listOf(VulkanDescriptorImageInfo(samplerHandle(32)), VulkanDescriptorImageInfo(samplerHandle(48))),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkWriteDescriptorSet>()
      write.writeTo(native, buffer)

      assertEquals(VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET, native.sType)
      assertEquals(write.dstSet?.nativePointer, native.dstSet)
      assertEquals(listOf(1u, 2u), listOf(native.dstBinding, native.dstArrayElement))
      assertEquals(VulkanDescriptorType.Sampler.vulkanValue, native.descriptorType)
      assertEquals(2u, native.descriptorCount)
      assertEquals(samplerHandle(48).nativePointer, native.pImageInfo?.get(1)?.sampler)
      assertNull(native.pBufferInfo)
      assertNull(native.pTexelBufferView)
    }
  }

  @Test
  fun `writing buffer descriptors sets only the buffers`() {
    val write = VulkanWriteDescriptorSet.Buffers(
      dstSet = null,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorType = VulkanDescriptorType.UniformBuffer,
      bufferInfos = listOf(VulkanDescriptorBufferInfo(bufferHandle(32), offset = 0u, range = 64u)),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkWriteDescriptorSet>()
      write.writeTo(native, buffer)

      assertNull(native.dstSet)
      assertEquals(1u, native.descriptorCount)
      assertEquals(64uL, native.pBufferInfo?.get(0)?.range)
      assertNull(native.pImageInfo)
      assertNull(native.pTexelBufferView)
    }
  }

  @Test
  fun `writing texel buffer descriptors sets only the views and they can be null`() {
    val write = VulkanWriteDescriptorSet.TexelBuffers(
      dstSet = null,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorType = VulkanDescriptorType.UniformTexelBuffer,
      texelBufferViews = listOf(null, bufferViewHandle(32)),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkWriteDescriptorSet>()
      write.writeTo(native, buffer)

      assertEquals(2u, native.descriptorCount)
      assertNull(native.pTexelBufferView?.get(0))
      assertEquals(bufferViewHandle(32).nativePointer, native.pTexelBufferView?.get(1))
      assertNull(native.pImageInfo)
      assertNull(native.pBufferInfo)
    }
  }

  @Test
  fun `writing descriptors with chained data has an own count`() {
    val block = VulkanWriteDescriptorSetInlineUniformBlock(data = byteArrayOf(1, 2, 3, 4))
    val write = VulkanWriteDescriptorSet.ChainedData(
      dstSet = null,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorCount = 4u,
      descriptorType = VulkanDescriptorType.InlineUniformBlock,
      next = listOf(block),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPushDescriptorSetInfo>()
      VulkanPushDescriptorSetInfo(stageFlags = VulkanShaderStageFlags.Vertex, descriptorWrites = listOf(write))
        .writeTo(native, buffer)

      val nativeWrite = native.pDescriptorWrites?.get(0)
      assertEquals(4u, nativeWrite?.descriptorCount)
      assertEquals(
        VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET_INLINE_UNIFORM_BLOCK,
        nativeWrite?.pNext?.reinterpret<VkBaseOutStructure>()?.pointed?.sType,
      )
    }
  }

  @Test
  fun `writing descriptors clears the pointers of a previous write`() {
    val images = VulkanWriteDescriptorSet.Images(
      dstSet = null,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorType = VulkanDescriptorType.Sampler,
      imageInfos = listOf(VulkanDescriptorImageInfo(samplerHandle(32))),
    )
    val buffers = VulkanWriteDescriptorSet.Buffers(
      dstSet = null,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorType = VulkanDescriptorType.UniformBuffer,
      bufferInfos = listOf(VulkanDescriptorBufferInfo(bufferHandle(32), offset = 0u, range = 64u)),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkWriteDescriptorSet>()
      images.writeTo(native, buffer)
      buffers.writeTo(native, buffer)

      assertNull(native.pImageInfo)
      assertEquals(64uL, native.pBufferInfo?.get(0)?.range)
    }
  }

  @Test
  fun `the size of shader code is in bytes`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkShaderModuleCreateInfo>()
      VulkanShaderModuleCreateInfo(code = uintArrayOf(0x07230203u, 7u, UInt.MAX_VALUE)).writeTo(native, buffer)

      assertEquals(12uL, native.codeSize)
      assertEquals(listOf(0x07230203u, 7u, UInt.MAX_VALUE), List(3) { native.pCode?.get(it) })
    }
  }

  @Test
  fun `shader code is compared by content`() {
    val createInfo = VulkanShaderModuleCreateInfo(code = uintArrayOf(1u, 2u))

    assertEquals(createInfo, VulkanShaderModuleCreateInfo(code = uintArrayOf(1u, 2u)))
    assertEquals(createInfo.hashCode(), VulkanShaderModuleCreateInfo(code = uintArrayOf(1u, 2u)).hashCode())
    assertNotEquals(createInfo, VulkanShaderModuleCreateInfo(code = uintArrayOf(1u, 3u)))
  }

  @Test
  fun `the sample mask must match the number of samples`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPipelineMultisampleStateCreateInfo>()

      multisampleState(VulkanSampleCountFlags.Count64, sampleMask = listOf(1u, 2u)).writeTo(native, buffer)
      assertEquals(2u, native.pSampleMask?.get(1))
      multisampleState(VulkanSampleCountFlags.Count1, sampleMask = listOf(1u)).writeTo(native, buffer)
      assertEquals(1u, native.pSampleMask?.get(0))
      multisampleState(VulkanSampleCountFlags.Count64, sampleMask = emptyList()).writeTo(native, buffer)
      assertNull(native.pSampleMask)

      assertFailsWith<IllegalArgumentException> {
        multisampleState(VulkanSampleCountFlags.Count64, sampleMask = listOf(1u)).writeTo(native, buffer)
      }
    }
  }

  @Test
  fun `the states of a graphics pipeline are null pointers if they are missing`() {
    val createInfo = VulkanGraphicsPipelineCreateInfo(
      multisampleState = multisampleState(VulkanSampleCountFlags.Count4, sampleMask = emptyList()),
      subpass = VulkanSubpassIndex(0u),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkGraphicsPipelineCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(4u, native.pMultisampleState?.pointed?.rasterizationSamples)
      assertNull(native.pDepthStencilState)
      assertNull(native.pStages)
      assertEquals(-1, native.basePipelineIndex)
    }
  }

  @Test
  fun `memory of unknown size is passed as a pointer`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkMemoryToImageCopy>()
      memoryToImageCopy(address = 4096).writeTo(native, buffer)

      assertEquals(4096L.toCPointer<VkBaseOutStructure>(), native.pHostPointer?.reinterpret())
    }
  }

  @Test
  fun `structs with a native pointer are compared by their values`() {
    val copy = memoryToImageCopy(address = 4096)

    assertEquals(copy, memoryToImageCopy(address = 4096))
    assertEquals(copy.hashCode(), memoryToImageCopy(address = 4096).hashCode())
    assertNotEquals(copy, memoryToImageCopy(address = 8192))
    assertContains(copy.toString(), "memoryRowLength=0, memoryImageHeight=0, imageSubresource=")
  }

  @Test
  fun `the devices of a group belong to the instance`() {
    val instance = instanceHandle(8)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPhysicalDeviceGroupProperties>()
      native.prepareForReading()
      assertEquals(VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES, native.sType)

      native.physicalDeviceCount = 2u
      native.physicalDevices[0] = 16L.toCPointer()
      native.physicalDevices[1] = 32L.toCPointer()
      native.subsetAllocation = 1u
      val group = native.read(instance)

      assertEquals(listOf(16uL, 32uL), group.physicalDevices.map { it.objectHandle })
      assertTrue(group.physicalDevices.all { it.instance == instance })
      assertTrue(group.subsetAllocation)
    }
  }

  @Test
  fun `lists of queried structs are filled by a second call`() {
    withScratchBuffer { buffer ->
      val keys = listOf(VulkanPhysicalDeviceDriverProperties, VulkanPhysicalDeviceHostImageCopyProperties)
      val native = buffer.alloc<VkPhysicalDeviceProperties2>()
      native.prepareForReading(buffer, keys)

      fillLayoutsAsDriver(native)
      assertFailsWith<IllegalStateException> { native.read(keys) }
      assertTrue(buffer.allocateLists(keys, native.pNext))
      fillLayoutsAsDriver(native)

      val properties = native.read(keys)[VulkanPhysicalDeviceHostImageCopyProperties]
      assertEquals(listOf(VulkanImageLayout.General, VulkanImageLayout.TransferSrcOptimal), properties.copySrcLayouts)
      assertEquals(emptyList(), properties.copyDstLayouts)
    }
  }

  @Test
  fun `structs without lists need no second call`() {
    withScratchBuffer { buffer ->
      val keys = listOf(VulkanPhysicalDeviceDriverProperties)
      val native = buffer.alloc<VkPhysicalDeviceProperties2>()
      native.prepareForReading(buffer, keys)

      assertFalse(buffer.allocateLists(keys, native.pNext))
    }
  }

  /** Returns the size of the list, or its elements if there is memory for them, like a driver. */
  private fun fillLayoutsAsDriver(native: VkPhysicalDeviceProperties2) {
    val struct = native.pNext?.reinterpret<VkBaseOutStructure>()?.pointed?.pNext
    val layouts = checkNotNull(struct).reinterpret<VkPhysicalDeviceHostImageCopyProperties>().pointed
    layouts.copySrcLayoutCount = 2u

    val array = layouts.pCopySrcLayouts ?: return
    array[0] = VK_IMAGE_LAYOUT_GENERAL
    array[1] = VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL
  }

  private fun memoryToImageCopy(address: Long) = VulkanMemoryToImageCopy(
    hostPointer = checkNotNull(address.toCPointer<VkBaseOutStructure>()),
    imageSubresource = VulkanImageSubresourceLayers(VulkanImageAspectFlags.Color, 0u, 0u, 1u),
    imageOffset = VulkanOffset3D(0, 0, 0),
    imageExtent = VulkanExtent3D(1u, 1u, 1u),
  )

  private fun multisampleState(samples: VulkanSampleCountFlags, sampleMask: List<UInt>) =
    VulkanPipelineMultisampleStateCreateInfo(rasterizationSamples = samples, sampleMask = sampleMask)
}
