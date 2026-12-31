package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class EnumTypeSourceTest {

  @Test
  fun `a constant refers to the C constant`() {
    val source = enumTypeSource(layoutWith(comment = null))

    assertContains(source, "inline value class VulkanLayout(val vulkanValue: UInt)")
    assertContains(source, "val General: VulkanLayout get() = VulkanLayout(VK_LAYOUT_GENERAL)")
    assertContains(source, "VK_LAYOUT_GENERAL -> \"General\"")
  }

  @Test
  fun `a signed enum has a signed value`() {
    val source = enumTypeSource(layoutWith(comment = null).copy(isSigned = true))

    assertContains(source, "inline value class VulkanLayout(val vulkanValue: Int)")
  }

  @Test
  fun `the version of a constant is documented only if it is newer than its type`() {
    val constants = listOf(VulkanConstant("VK_LAYOUT_OLD", "1.1", null), VulkanConstant("VK_LAYOUT_NEW", "1.2", null))

    val source = enumTypeSource(VulkanEnum("VkLayout", "1.1", constants, isSigned = false))

    val versions = Regex("@since Vulkan (.*)").findAll(source).map { it.groupValues[1] }.toList()
    assertEquals(listOf("1.1", "1.2"), versions)
  }

  @Test
  fun `the extension of a constant is documented`() {
    val constant = VulkanConstant("VK_LAYOUT_PRESENT_KHR", "1.0", null, extension = "VK_KHR_swapchain")

    val source = enumTypeSource(VulkanEnum("VkLayout", "1.0", listOf(constant), isSigned = false))

    assertContains(source, "`VK_LAYOUT_PRESENT_KHR`\n     *\n     * Requires the extension `VK_KHR_swapchain`.\n")
  }

  @Test
  fun `flags get a constant for no flags`() {
    val source = enumTypeSource(flagsWith("VK_USAGE_SRC_BIT"))

    assertContains(source, "val None: VulkanUsageFlags get() = VulkanUsageFlags(0u)")
  }

  @Test
  fun `flags with a Vulkan constant for no flags do not get another one`() {
    val source = enumTypeSource(flagsWith("VK_USAGE_NONE", "VK_USAGE_SRC_BIT"))

    assertContains(source, "val None: VulkanUsageFlags get() = VulkanUsageFlags(VK_USAGE_NONE)")
    assertFalse("(0u)" in source)
  }

  @Test
  fun `a comment of the registry cannot end the KDoc comment`() {
    val source = enumTypeSource(layoutWith(comment = "*/ val injected = 1 /*"))

    assertFalse("*/ val injected" in source)
  }

  @Test
  fun `references to chapters of the specification are left out`() {
    val source = enumTypeSource(layoutWith(comment = "The device was lost. See <<devsandqueues-lost-device>>"))

    assertContains(source, "/** `VK_LAYOUT_GENERAL`: The device was lost. */")
  }

  private fun layoutWith(comment: String?) =
    VulkanEnum("VkLayout", "1.0", listOf(VulkanConstant("VK_LAYOUT_GENERAL", "1.0", comment)), isSigned = false)

  private fun flagsWith(vararg constantNames: String): VulkanFlags {
    val constants = constantNames.map { VulkanConstant(it, "1.0", null) }
    return VulkanFlags("VkUsageFlags", "1.0", constants, is64Bit = false, bitsName = null)
  }
}
