@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ATTACHMENT_UNUSED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_COMPONENT_SWIZZLE_IDENTITY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_ASPECT_COLOR_BIT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_LAYOUT_GENERAL
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_TRUE
import io.github.kotlinopenfoundation.vulkan.cinterop.VkAttachmentReference
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBufferImageCopy
import io.github.kotlinopenfoundation.vulkan.cinterop.VkComponentMapping
import io.github.kotlinopenfoundation.vulkan.cinterop.VkConformanceVersion
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDescriptorBufferInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkMemoryHeap
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceFeatures
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBlendFactor
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanColorComponentFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageAspectFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanMemoryHeapFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanAttachmentIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SimpleStructsTest {

  @Test
  fun `numbers and flags and nested structs are copied`() {
    val copy = VulkanBufferImageCopy(
      bufferOffset = 1uL shl 40,
      imageSubresource = VulkanImageSubresourceLayers(
        aspectMask = VulkanImageAspectFlags.Color, mipLevel = 1u, baseArrayLayer = 2u, layerCount = 3u,
      ),
      imageOffset = VulkanOffset3D(x = -1, y = 5, z = 6),
      imageExtent = VulkanExtent3D(width = 7u, height = 8u, depth = 9u),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkBufferImageCopy>()
      copy.writeTo(native, buffer)

      assertEquals(1uL shl 40, native.bufferOffset)
      assertEquals(0u, native.bufferRowLength)
      assertEquals(VK_IMAGE_ASPECT_COLOR_BIT, native.imageSubresource.aspectMask)
      assertEquals(3u, native.imageSubresource.layerCount)
      assertEquals(-1, native.imageOffset.x)
      assertEquals(9u, native.imageExtent.depth)
      assertEquals(copy, native.read())
    }
  }

  @Test
  fun `enums and special indices are copied`() {
    val reference = VulkanAttachmentReference(VulkanAttachmentIndex.Unused, VulkanImageLayout.General)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkAttachmentReference>()
      reference.writeTo(native, buffer)

      assertEquals(VK_ATTACHMENT_UNUSED, native.attachment)
      assertEquals(VK_IMAGE_LAYOUT_GENERAL, native.layout)
      assertEquals(reference, native.read())
    }
  }

  @Test
  fun `handles are copied and can be null`() {
    val withBuffer = VulkanDescriptorBufferInfo(buffer = bufferHandle(16), offset = 1u, range = 2u)
    val withoutBuffer = VulkanDescriptorBufferInfo(offset = 1u, range = 2u)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDescriptorBufferInfo>()

      withBuffer.writeTo(native, buffer)
      assertEquals(withBuffer.buffer?.nativePointer, native.buffer)
      assertEquals(withBuffer, native.read())

      withoutBuffer.writeTo(native, buffer)
      assertNull(native.buffer)
      assertEquals(withoutBuffer, native.read())
    }
  }

  @Test
  fun `only the enabled features are set`() {
    val features = VulkanPhysicalDeviceFeatures(geometryShader = true, inheritedQueries = true)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPhysicalDeviceFeatures>()
      features.writeTo(native, buffer)

      assertEquals(VK_TRUE, native.geometryShader)
      assertEquals(VK_TRUE, native.inheritedQueries)
      assertEquals(0u, native.robustBufferAccess)
      assertEquals(features, native.read())
    }
  }

  @Test
  fun `numbers of eight bits are copied`() {
    val version = VulkanConformanceVersion(major = 1u, minor = 4u, subminor = 0u, patch = 255u)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkConformanceVersion>()
      version.writeTo(native, buffer)

      assertEquals(version, native.read())
    }
  }

  @Test
  fun `a struct filled by Vulkan is read`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkMemoryHeap>()
      native.size = 1024u
      native.flags = VK_MEMORY_HEAP_DEVICE_LOCAL_BIT

      assertEquals(VulkanMemoryHeap(size = 1024u, flags = VulkanMemoryHeapFlags.DeviceLocal), native.read())
    }
  }

  @Test
  fun `unused members have default values`() {
    val blendState = VulkanPipelineColorBlendAttachmentState(colorWriteMask = VulkanColorComponentFlags.R)
    assertFalse(blendState.blendEnable)
    assertEquals(VulkanBlendFactor.Zero, blendState.srcColorBlendFactor)

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkComponentMapping>()
      VulkanComponentMapping().writeTo(native, buffer)

      assertEquals(VK_COMPONENT_SWIZZLE_IDENTITY, native.a)
    }
  }
}
