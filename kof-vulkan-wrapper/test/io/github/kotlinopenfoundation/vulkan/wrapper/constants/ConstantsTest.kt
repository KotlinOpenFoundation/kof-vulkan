package io.github.kotlinopenfoundation.vulkan.wrapper.constants

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanInstanceCreateFlags
import kotlin.test.Test
import kotlin.test.assertEquals

class ConstantsTest {

  @Test
  fun `constants have the values of the Vulkan specification`() {
    assertEquals(ULong.MAX_VALUE, VK_WHOLE_SIZE)
    assertEquals(UInt.MAX_VALUE, VK_REMAINING_MIP_LEVELS)
    assertEquals(UInt.MAX_VALUE, VK_REMAINING_ARRAY_LAYERS)
    assertEquals(1000f, VK_LOD_CLAMP_NONE)
    assertEquals("VK_KHR_portability_enumeration", VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME)
  }

  @Test
  fun `the flag for portability has a name`() {
    assertEquals(1u, VulkanInstanceCreateFlags.EnumeratePortability.vulkanValue)
    assertEquals("EnumeratePortability", VulkanInstanceCreateFlags.EnumeratePortability.toString())
  }
}
