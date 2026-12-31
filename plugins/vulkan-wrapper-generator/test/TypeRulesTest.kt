package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private val extent = "VkExtent2D" to """<type category="struct" name="VkExtent2D"/>"""

class TypeRulesTest {

  @Test
  fun `types that are generated, have a rule or need no class are accepted`() {
    val registry = registryWithTypes(
      extent,
      "VkOldExtent" to """<type category="struct" name="VkOldExtent" alias="VkExtent2D"/>""",
      "VkClearValue" to """<type category="union" name="VkClearValue"/>""",
      "PFN_vkVoidFunction" to """<type category="funcpointer" name="PFN_vkVoidFunction"/>""",
      "vk_platform" to """<type category="include" name="vk_platform"/>""",
      "VK_NULL_HANDLE" to """<type category="define" name="VK_NULL_HANDLE"/>""",
      "VkBool32" to """<type category="basetype" name="VkBool32"/>""",
      "VkUsageFlagBits" to """<type category="enum" name="VkUsageFlagBits"/>""",
      "VkUsageFlags" to
        """<type category="bitmask" requires="VkUsageFlagBits" name="VkUsageFlags"><type>VkFlags</type></type>""",
      "VkDevice" to handle("VkDevice", "VK_DEFINE_HANDLE"),
      "VkBuffer" to handle("VkBuffer", "VK_DEFINE_NON_DISPATCHABLE_HANDLE"),
      enums = """<enums name="VkUsageFlagBits" type="bitmask"/>""",
    )

    checkForUnknownTypes(registry)
  }

  @Test
  fun `types that would be left out unnoticed are rejected`() {
    val types = listOf(
      "VkNewValue" to """<type category="union" name="VkNewValue"/>""",
      "PFN_vkNewFunction" to """<type category="funcpointer" name="PFN_vkNewFunction"/>""",
      "VkOldName" to """<type category="struct" name="VkOldName" alias="VkMissing"/>""",
      "VkUndefined" to "",
      "VkNewFlagBits" to """<type category="enum" name="VkNewFlagBits"/>""",
      "VkNewQueue" to handle("VkNewQueue", "VK_DEFINE_HANDLE"),
    )

    types.forEach { type ->
      val registry = registryWithTypes(extent, type, enums = """<enums name="VkNewFlagBits" type="bitmask"/>""")

      val failure = assertFailsWith<IllegalStateException>(type.first) { checkForUnknownTypes(registry) }
      assertContains(failure.message.orEmpty(), "[${type.first}]")
    }
  }

  @Test
  fun `a rule for a type that the core does not have is rejected`() {
    val names = handWrittenTypes + dispatchableHandles + hiddenTypes

    checkTypeRules(names + "VkExtent2D")
    assertFailsWith<IllegalStateException> { checkTypeRules(names - "VkClearValue") }
    assertFailsWith<IllegalStateException> { checkTypeRules(names - "VkQueue") }
    assertFailsWith<IllegalStateException> { checkTypeRules(names - "VkAllocationCallbacks") }
  }

  @Test
  fun `a hand-written class has to extend the chains that the registry allows`() {
    val stage = VulkanStruct("VkPipelineShaderStageCreateInfo", VERSION_1_0, isReturnedOnly = false, emptyList())
    val pipeline = stage.copy(name = "VkComputePipelineCreateInfo")

    checkHandWrittenChains(listOf(stage, pipeline, shaderIn(stage.name, "VkPipelineCreateInfoARM")))
    assertFailsWith<IllegalStateException> {
      checkHandWrittenChains(listOf(stage, pipeline, shaderIn(stage.name, pipeline.name)))
    }
    assertFailsWith<IllegalStateException> { checkHandWrittenChains(listOf(stage, pipeline, shaderIn())) }
  }

  @Test
  fun `structs with a hand-written class are not generated`() {
    val registry = registryWithTypes(
      extent,
      "VkShaderModuleCreateInfo" to """<type category="struct" name="VkShaderModuleCreateInfo"/>""",
    )

    assertEquals(listOf("VkExtent2D"), wrapperStructsOf(registry).map { it.struct.name })
  }

  @Test
  fun `a struct that the generator does not support is rejected`() {
    val registry = registryWithTypes(
      "VkCallbacks" to """
        <type category="struct" name="VkCallbacks">
          <member><type>PFN_vkFreeFunction</type> <name>pfnFree</name></member>
        </type>
      """,
    )

    val failure = assertFailsWith<IllegalStateException> { wrapperStructsOf(registry) }
    assertContains(failure.message.orEmpty(), "VkCallbacks")
  }

  @Test
  fun `types with the same Kotlin name are rejected`() {
    val sources = listOf("VulkanBufferHandle" to "handle", "VulkanExtent2D" to "struct")

    assertEquals(sources.toMap(), uniqueByFile(sources))
    val failure = assertFailsWith<IllegalStateException> { uniqueByFile(sources + ("VulkanBufferHandle" to "struct")) }
    assertContains(failure.message.orEmpty(), "[VulkanBufferHandle]")
  }

  private fun wrapperStructsOf(registry: VulkanRegistry): List<WrapperStruct> {
    val structs = registry.structs()
    return wrapperStructs(StructMemberMapper(registry.enumTypes(), registry.handles(), structs), structs, structs)
  }

  private fun handle(name: String, macro: String) =
    """<type category="handle" objtypeenum="VK_OBJECT_TYPE"><type>$macro</type>(<name>$name</name>)</type>"""

  private fun shaderIn(vararg extendedStructs: String): VulkanStruct {
    val chain = VulkanChain("VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO", extendedStructs = extendedStructs.toList())
    return VulkanStruct("VkShaderModuleCreateInfo", VERSION_1_0, isReturnedOnly = false, emptyList(), chain)
  }
}
