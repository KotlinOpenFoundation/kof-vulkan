package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.test.Test
import kotlin.test.assertTrue

/** Has no opt-ins, as applications must not need any to use chains. */
class ChainAccessTest {

  @Test
  fun `applications create chains and get their structs without opt-in`() {
    val features = VulkanPhysicalDeviceFeatures2(
      features = VulkanPhysicalDeviceFeatures(geometryShader = true),
      next = listOf(VulkanPhysicalDeviceVulkan13Features(dynamicRendering = true)),
    )

    assertTrue(features[VulkanPhysicalDeviceVulkan13Features].dynamicRendering)
  }
}
