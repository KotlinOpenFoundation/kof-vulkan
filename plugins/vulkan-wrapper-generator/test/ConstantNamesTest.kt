package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConstantNamesTest {

  @Test
  fun `the prefix of the enum is dropped`() {
    assertEquals("TransferDstOptimal", nameOf("VkImageLayout", "VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL"))
  }

  @Test
  fun `only the common part of the prefix is dropped`() {
    assertEquals("ErrorDeviceLost", nameOf("VkResult", "VK_ERROR_DEVICE_LOST"))
  }

  @Test
  fun `letters after a digit are capital`() {
    assertEquals("R8G8B8A8Unorm", nameOf("VkFormat", "VK_FORMAT_R8G8B8A8_UNORM"))
  }

  @Test
  fun `lower case letters are kept`() {
    assertEquals("Astc4x4SfloatBlock", nameOf("VkFormat", "VK_FORMAT_ASTC_4x4_SFLOAT_BLOCK"))
  }

  @Test
  fun `two numbers are separated by an underscore`() {
    assertEquals("G8B8R8_2Plane420Unorm", nameOf("VkFormat", "VK_FORMAT_G8_B8R8_2PLANE_420_UNORM"))
  }

  @Test
  fun `a name starting with a digit gets the last word of the enum`() {
    assertEquals("Type2D", nameOf("VkImageType", "VK_IMAGE_TYPE_2D"))
  }

  @Test
  fun `constants with the same Kotlin name are rejected`() {
    val enum = vulkanEnum("VkFormat", "VK_FORMAT_R8_G8", "VK_FORMAT_R8G8")

    assertFailsWith<IllegalStateException> { constantNames(enum) }
  }

  @Test
  fun `a constant with only the name of its type is rejected`() {
    assertFailsWith<IllegalStateException> { nameOf("VkFormat", "VK_FORMAT") }
  }

  @Test
  fun `the bit suffix of flags is dropped`() {
    assertEquals("TransferDst", flagNameOf("VkBufferUsageFlags", "VK_BUFFER_USAGE_TRANSFER_DST_BIT"))
    assertEquals("AllGraphics", flagNameOf("VkShaderStageFlags", "VK_SHADER_STAGE_ALL_GRAPHICS"))
  }

  @Test
  fun `the suffix of Khronos extensions is dropped`() {
    val constant = "VK_INSTANCE_CREATE_ENUMERATE_PORTABILITY_BIT_KHR"

    assertEquals("EnumeratePortability", flagNameOf("VkInstanceCreateFlags", constant))
    assertEquals("PresentSrc", nameOf("VkImageLayout", "VK_IMAGE_LAYOUT_PRESENT_SRC_KHR"))
  }

  @Test
  fun `the suffix of another extension is kept for constants of the core`() {
    assertEquals("DebugReportEXT", nameOf("VkObjectType", "VK_OBJECT_TYPE_DEBUG_REPORT_EXT"))
  }

  @Test
  fun `the suffix is dropped if the type has it too`() {
    val constant = "VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT"

    assertEquals("Error", flagNameOf("VkDebugUtilsMessageSeverityFlagsEXT", constant))
    assertEquals("Fifo", nameOf("VkPresentModeKHR", "VK_PRESENT_MODE_FIFO_KHR"))
  }

  @Test
  fun `the number of flags is part of the prefix`() {
    assertEquals("Copy", flagNameOf("VkPipelineStageFlags2", "VK_PIPELINE_STAGE_2_COPY_BIT"))
  }

  @Test
  fun `a flag starting with a digit gets the word before Flags`() {
    assertEquals("Count1", flagNameOf("VkSampleCountFlags", "VK_SAMPLE_COUNT_1_BIT"))
  }

  private fun nameOf(enumName: String, constantName: String): String =
    constantNames(vulkanEnum(enumName, constantName)).getValue(constantName)

  private fun flagNameOf(flagsName: String, constantName: String): String {
    val constants = listOf(VulkanConstant(constantName, VERSION_1_0, null))
    val flags = VulkanFlags(flagsName, VERSION_1_0, constants, is64Bit = false, bitsName = null)
    return constantNames(flags).getValue(constantName)
  }

  private fun vulkanEnum(name: String, vararg constantNames: String) =
    VulkanEnum(name, VERSION_1_0, constantNames.map { VulkanConstant(it, VERSION_1_0, null) }, isSigned = false)
}
