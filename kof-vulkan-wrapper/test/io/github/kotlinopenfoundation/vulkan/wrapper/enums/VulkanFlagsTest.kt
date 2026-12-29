@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.enums

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_BUFFER_USAGE_TRANSFER_DST_BIT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_BUFFER_USAGE_VERTEX_BUFFER_BIT
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VulkanFlagsTest {

  private val transferAndVertex = VulkanBufferUsageFlags.TransferDst + VulkanBufferUsageFlags.VertexBuffer

  @Test
  fun `added flags have the values of all C constants`() {
    assertEquals(VK_BUFFER_USAGE_TRANSFER_DST_BIT or VK_BUFFER_USAGE_VERTEX_BUFFER_BIT, transferAndVertex.vulkanValue)
  }

  @Test
  fun `only the subtracted flags are removed`() {
    val flags = transferAndVertex - VulkanBufferUsageFlags.TransferDst - VulkanBufferUsageFlags.IndexBuffer

    assertEquals(VulkanBufferUsageFlags.VertexBuffer, flags)
  }

  @Test
  fun `flags are contained only if all of them are set`() {
    assertTrue(VulkanBufferUsageFlags.VertexBuffer in transferAndVertex)
    assertTrue(transferAndVertex in transferAndVertex)
    assertFalse(transferAndVertex in VulkanBufferUsageFlags.VertexBuffer)
    assertFalse(VulkanBufferUsageFlags.IndexBuffer in transferAndVertex)
  }

  @Test
  fun `flags are printed with their names`() {
    assertEquals("TransferDst + VertexBuffer", transferAndVertex.toString())
  }

  @Test
  fun `a combination with a constant is printed with its name`() {
    assertEquals("FrontAndBack", (VulkanCullModeFlags.Front + VulkanCullModeFlags.Back).toString())
  }

  @Test
  fun `no flags are printed as None`() {
    assertEquals("None", VulkanCullModeFlags.None.toString())
    assertEquals("None", VulkanBufferUsageFlags.None.toString())
    assertEquals("None", VulkanDeviceCreateFlags.None.toString())
  }

  @Test
  fun `flags without a constant are kept and printed with their number`() {
    val flags = VulkanBufferUsageFlags(0x80000001u)

    assertEquals(0x80000001u, flags.vulkanValue)
    assertEquals("TransferSrc + 0x80000000", flags.toString())
  }

  @Test
  fun `flags with 64 bits keep the upper bits`() {
    val flags = VulkanPipelineStageFlags2.Copy + VulkanPipelineStageFlags2(1uL shl 63)

    assertEquals("Copy + 0x8000000000000000", flags.toString())
  }
}
