package io.github.kotlinopenfoundation.vulkan.wrapper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class VulkanApiVersionTest {

  @Test
  fun `a version consists of its numbers`() {
    val version = VulkanApiVersion.of(major = 127u, minor = 1023u, patch = 4095u, variant = 7u)

    assertEquals(UInt.MAX_VALUE, version.vulkanValue)
    assertEquals(listOf(7u, 127u, 1023u, 4095u), listOf(version.variant, version.major, version.minor, version.patch))
  }

  @Test
  fun `the constants are the versions of Vulkan`() {
    assertEquals(VulkanApiVersion.of(1u, 0u), VulkanApiVersion.V1_0)
    assertEquals(VulkanApiVersion.of(1u, 1u), VulkanApiVersion.V1_1)
    assertEquals(VulkanApiVersion.of(1u, 2u), VulkanApiVersion.V1_2)
    assertEquals(VulkanApiVersion.of(1u, 3u), VulkanApiVersion.V1_3)
    assertEquals(VulkanApiVersion.of(1u, 4u), VulkanApiVersion.V1_4)
  }

  @Test
  fun `versions are compared by their numbers`() {
    assertTrue(VulkanApiVersion.of(1u, 3u, 300u) < VulkanApiVersion.V1_4)
  }

  @Test
  fun `the variant is printed only for other APIs than Vulkan`() {
    assertEquals("1.3.250", VulkanApiVersion.of(1u, 3u, 250u).toString())
    assertEquals("1.0.0 (variant 1)", VulkanApiVersion.of(1u, 0u, variant = 1u).toString())
  }

  @Test
  fun `numbers that do not fit are rejected`() {
    assertFailsWith<IllegalArgumentException> { VulkanApiVersion.of(128u, 0u) }
    assertFailsWith<IllegalArgumentException> { VulkanApiVersion.of(1u, 1024u) }
    assertFailsWith<IllegalArgumentException> { VulkanApiVersion.of(1u, 0u, patch = 4096u) }
    assertFailsWith<IllegalArgumentException> { VulkanApiVersion.of(1u, 0u, variant = 8u) }
  }
}
