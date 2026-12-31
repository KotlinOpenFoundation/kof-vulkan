package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val INSTANCE_FLAGS = """
  <types>
    <type category="enum" name="VkInstanceCreateFlagBits"/>
    <type category="bitmask" requires="VkInstanceCreateFlagBits" name="VkInstanceCreateFlags">
      <type>VkFlags</type>
    </type>
  </types>
  <enums name="VkInstanceCreateFlagBits" type="bitmask"/>
  <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
    <require><type name="VkInstanceCreateFlags"/><enum name="VK_WHOLE_SIZE"/></require>
  </feature>
"""

private const val EXTENSION_CONSTANTS = """
  <enum value="1" name="VK_KHR_PORTABILITY_ENUMERATION_SPEC_VERSION"/>
  <enum bitpos="0" extends="VkInstanceCreateFlagBits" name="VK_INSTANCE_CREATE_ENUMERATE_PORTABILITY_BIT_KHR"/>
"""

class ConstantRulesTest {

  @Test
  fun `a constant without a rule is rejected`() {
    val names = handWrittenConstants + hiddenConstants
    checkConstantRules(names)

    val failure = assertFailsWith<IllegalStateException> { checkConstantRules(names + "VK_NEW_LIMIT") }
    assertContains(failure.message.orEmpty(), "[VK_NEW_LIMIT]")
  }

  @Test
  fun `a rule for a constant that the core does not have is rejected`() {
    val names = handWrittenConstants + hiddenConstants

    listOf("VK_WHOLE_SIZE", "VK_UUID_SIZE").forEach { name ->
      val failure = assertFailsWith<IllegalStateException> { checkConstantRules(names - name) }
      assertContains(failure.message.orEmpty(), "[$name]")
    }
  }

  @Test
  fun `flags have the constants of an extension of the core module`() {
    val registry = registryWithExtension("VK_KHR_portability_enumeration", "<require>$EXTENSION_CONSTANTS</require>")

    val constant = VulkanConstant(
      "VK_INSTANCE_CREATE_ENUMERATE_PORTABILITY_BIT_KHR",
      sinceVersion = "1.0",
      comment = null,
      extension = "VK_KHR_portability_enumeration",
    )
    assertEquals(listOf(constant), registry.coreEnumTypes().single().constants)
  }

  @Test
  fun `an enum has the constants of an extension of the core module`() {
    val registry = registry(
      """
      <types><type category="enum" name="VkFilter"/></types>
      <enums name="VkFilter" type="enum"><enum value="0" name="VK_FILTER_NEAREST"/></enums>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkFilter"/></require></feature>
      <extensions>
        <extension name="VK_KHR_portability_enumeration" supported="vulkan">
          <require><enum offset="0" extends="VkFilter" name="VK_FILTER_CUBIC_KHR"/></require>
        </extension>
      </extensions>
      """,
    )

    val constants = registry.coreEnumTypes().single().constants
    assertEquals(listOf("VK_FILTER_NEAREST", "VK_FILTER_CUBIC_KHR"), constants.map { it.name })
  }

  @Test
  fun `constants of no enum are those of the core and its extensions`() {
    val registry = registryWithExtension("VK_KHR_portability_enumeration", "<require>$EXTENSION_CONSTANTS</require>")
    val other = registryWithExtension("VK_KHR_swapchain", "<require>$EXTENSION_CONSTANTS</require>")

    assertEquals(
      setOf("VK_WHOLE_SIZE", "VK_KHR_PORTABILITY_ENUMERATION_SPEC_VERSION"),
      registry.coreConstantNames(),
    )
    assertEquals(setOf("VK_WHOLE_SIZE"), other.coreConstantNames())
  }

  @Test
  fun `an extension of the core module with more than constants is rejected`() {
    val contents = listOf(
      """<require><type name="VkNewStruct"/></require>""",
      """<require><command name="vkNewFunction"/></require>""",
      """<require depends="VK_VERSION_1_1">$EXTENSION_CONSTANTS</require>""",
    )

    contents.forEach { content ->
      assertFailsWith<IllegalStateException>(content) {
        registryWithExtension("VK_KHR_portability_enumeration", content)
      }
    }
  }

  private fun registryWithExtension(name: String, content: String): VulkanRegistry = registry(
    """
    $INSTANCE_FLAGS
    <extensions><extension name="$name" supported="vulkan">$content</extension></extensions>
    """,
  )
}
