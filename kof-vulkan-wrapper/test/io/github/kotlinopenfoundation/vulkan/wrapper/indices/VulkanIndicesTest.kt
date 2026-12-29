package io.github.kotlinopenfoundation.vulkan.wrapper.indices

import kotlin.test.Test
import kotlin.test.assertEquals

class VulkanIndicesTest {

  @Test
  fun `special values are the highest number`() {
    assertEquals(UInt.MAX_VALUE, VulkanAttachmentIndex.Unused.vulkanValue)
    assertEquals(UInt.MAX_VALUE, VulkanSubpassIndex.External.vulkanValue)
  }

  @Test
  fun `special values are printed with their name and others as numbers`() {
    assertEquals("Unused, 1", "${VulkanAttachmentIndex.Unused}, ${VulkanAttachmentIndex(1u)}")
    assertEquals("External, 0", "${VulkanSubpassIndex.External}, ${VulkanSubpassIndex(0u)}")
  }
}
