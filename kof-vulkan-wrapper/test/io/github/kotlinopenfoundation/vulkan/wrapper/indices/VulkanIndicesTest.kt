package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import kotlin.test.Test
import kotlin.test.assertEquals

class VulkanIndicesTest {

  @Test
  fun `special values are the highest numbers`() {
    assertEquals(UInt.MAX_VALUE, VulkanAttachmentIndex.Unused.vulkanValue)
    assertEquals(UInt.MAX_VALUE, VulkanInputAttachmentIndex.Unused.vulkanValue)
    assertEquals(UInt.MAX_VALUE, VulkanColorAttachmentLocation.Unused.vulkanValue)
    assertEquals(UInt.MAX_VALUE, VulkanSubpassIndex.External.vulkanValue)
    assertEquals(UInt.MAX_VALUE, VulkanQueueFamilyIndex.Ignored.vulkanValue)
    assertEquals(UInt.MAX_VALUE - 1u, VulkanQueueFamilyIndex.External.vulkanValue)
  }

  @Test
  fun `special values are printed with their name and others as numbers`() {
    assertEquals("Unused, 1", "${VulkanAttachmentIndex.Unused}, ${VulkanAttachmentIndex(1u)}")
    assertEquals("Unused, 1", "${VulkanInputAttachmentIndex.Unused}, ${VulkanInputAttachmentIndex(1u)}")
    assertEquals("Unused, 1", "${VulkanColorAttachmentLocation.Unused}, ${VulkanColorAttachmentLocation(1u)}")
    assertEquals("External, 0", "${VulkanSubpassIndex.External}, ${VulkanSubpassIndex(0u)}")
    assertEquals("Ignored, External", "${VulkanQueueFamilyIndex.Ignored}, ${VulkanQueueFamilyIndex.External}")
    assertEquals("2", VulkanQueueFamilyIndex(2u).toString())
  }
}
