package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ChainSourceTest {

  private val input = VulkanStruct("VkInput", VERSION_1_0, isReturnedOnly = false, emptyList())
  private val output = VulkanStruct("VkOutput", VERSION_1_0, isReturnedOnly = true, emptyList())

  @Test
  fun `structs in the chain of a struct for Vulkan have to be written`() {
    assertContains(extensionInterfaceSource(input), "interface VulkanInputExtension : VulkanChainElement\n")
  }

  @Test
  fun `structs in the chain of a returned struct are not written`() {
    assertFalse("VulkanChainElement" in extensionInterfaceSource(output))
  }

  @Test
  fun `applications cannot implement the interface without opt-in`() {
    assertContains(extensionInterfaceSource(input), "@SubclassOptInRequired(VulkanModuleApi::class)\ninterface")
  }

  @Test
  fun `a raw struct can be in all chains`() {
    assertContains(
      rawStructSource(listOf(input, output)),
      "  VulkanChainKey<VulkanRawStruct>,\n  VulkanInputExtension,\n  VulkanOutputExtension {\n",
    )
  }

  @Test
  fun `a raw struct can only be used once`() {
    assertContains(rawStructSource(listOf(input)), "    scratch.useOnce(nativePointer)\n")
  }
}
