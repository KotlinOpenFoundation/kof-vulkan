@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.enums

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_DEVICE_LOST
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_FORMAT_R8G8B8A8_UNORM
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_LAYOUT_VIDEO_DECODE_DST_KHR
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals

class VulkanEnumsTest {

  @Test
  fun `constants have the values of the C constants`() {
    assertEquals(VK_FORMAT_R8G8B8A8_UNORM, VulkanFormat.R8G8B8A8Unorm.vulkanValue)
    assertEquals(VK_ERROR_DEVICE_LOST, VulkanResult.ErrorDeviceLost.vulkanValue)
  }

  @Test
  fun `a constant is printed with its name`() {
    assertEquals("Type2D", VulkanImageType.Type2D.toString())
  }

  @Test
  fun `a value without a constant is kept and printed with its number`() {
    val videoTarget = VulkanImageLayout(VK_IMAGE_LAYOUT_VIDEO_DECODE_DST_KHR)

    assertEquals(VK_IMAGE_LAYOUT_VIDEO_DECODE_DST_KHR, videoTarget.vulkanValue)
    assertEquals("VulkanImageLayout(1000024000)", videoTarget.toString())
  }
}
