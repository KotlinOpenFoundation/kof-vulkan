package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val BARRIER = """
  <command>
    <proto><type>void</type> <name>vkCmdBarrier2</name></proto>
    <param><type>VkCommandBuffer</type> <name>commandBuffer</name></param>
  </command>
"""

class VulkanFunctionTest {

  @Test
  fun `a function of the core has its version and the handle of its first parameter`() {
    val registry = registryWithBarrier()

    val variants = listOf(VulkanFunctionVariant("vkCmdBarrier2", setOf("VK_VERSION_1_3")))
    assertEquals(listOf(VulkanFunction("vkCmdBarrier2", "VkCommandBuffer", variants)), registry.coreFunctions())
  }

  @Test
  fun `aliases need one of their extensions`() {
    val variants = aliasVariants(
      extension("VK_KHR_synchronization2"),
      extension("VK_EXT_shader_object"),
    )

    assertEquals(listOf(setOf("VK_KHR_synchronization2"), setOf("VK_EXT_shader_object")), variants)
  }

  @Test
  fun `an alias can need more than its extension`() {
    val variants = aliasVariants(
      extension("VK_KHR_push", depends = "VK_VERSION_1_1,VK_KHR_template"),
      extension("VK_KHR_template", depends = "VK_KHR_push"),
      extension("VK_KHR_other", depends = "VK_KHR_push+VK_KHR_template"),
    )

    assertEquals(
      listOf(
        setOf("VK_KHR_push", "VK_VERSION_1_1"),
        setOf("VK_KHR_push", "VK_KHR_template"),
        setOf("VK_KHR_other", "VK_KHR_push", "VK_KHR_template"),
      ),
      variants,
    )
  }

  @Test
  fun `aliases of extensions for Vulkan SC and of disabled ones are left out`() {
    val variants = aliasVariants(
      extension("VK_KHR_safety", supported = "vulkansc"),
      extension("VK_KHR_disabled", supported = "disabled"),
      extension("VK_KHR_both", supported = "vulkan,vulkansc"),
    )

    assertEquals(listOf(setOf("VK_KHR_both")), variants)
  }

  @Test
  fun `conditions that the generator does not understand or that contain code are rejected`() {
    listOf("VK_KHR_a+VK_KHR_b,VK_KHR_c", "(VK_KHR_a,VK_KHR_b)", "VK_KHR_a\", run(), \"").forEach { condition ->
      val escaped = condition.replace("\"", "&quot;")

      assertFailsWith<RuntimeException>(condition) { aliasVariants(extension("VK_KHR_new", depends = escaped)) }
    }
  }

  @Test
  fun `a function without a definition is rejected`() {
    val registry = registry(
      """
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><command name="vkMissing"/></require></feature>
      """,
    )

    assertFailsWith<IllegalStateException> { registry.coreFunctions() }
  }

  @Test
  fun `functions belong to the handle that loads them`() {
    val ownersByType = mapOf(
      "uint32_t" to VulkanFunctionOwner.Loader,
      "VkInstance" to VulkanFunctionOwner.Instance,
      "VkPhysicalDevice" to VulkanFunctionOwner.PhysicalDevice,
      "VkDevice" to VulkanFunctionOwner.Device,
      "VkQueue" to VulkanFunctionOwner.Device,
      "VkCommandBuffer" to VulkanFunctionOwner.Device,
    )

    assertEquals(ownersByType, ownersByType.mapValues { (type, _) -> function("vkAny", type).owner })
  }

  @Test
  fun `the table has the pointers of the functions and what they need`() {
    val variants = arrayOf(
      VulkanFunctionVariant("vkCmdBarrier2", setOf("VK_VERSION_1_3")),
      VulkanFunctionVariant("vkCmdBarrier2KHR", setOf("VK_KHR_push", "VK_VERSION_1_1")),
    )

    val source =
      functionTableSource(VulkanFunctionOwner.Device, listOf(function("vkCmdBarrier2", "VkCommandBuffer", *variants)))

    assertContains(source, "class VulkanDeviceFunctions(val source: VulkanFunctionSource) {\n")
    assertContains(source, "  val vkCmdBarrier2: PFN_vkCmdBarrier2? = source.find(\"vkCmdBarrier2\")?.reinterpret()\n")
    assertContains(source, "internal val deviceFunctionVariants: Map<String, List<VulkanFunctionVariant>> = mapOf(\n")
    assertContains(
      source,
      "  \"vkCmdBarrier2\" to listOf(\n" +
        "    VulkanFunctionVariant(\"vkCmdBarrier2\", \"VK_VERSION_1_3\"),\n" +
        "    VulkanFunctionVariant(\"vkCmdBarrier2KHR\", \"VK_KHR_push\", \"VK_VERSION_1_1\"),\n",
    )
  }

  @Test
  fun `a table with functions of another handle is rejected`() {
    val functions = listOf(function("vkCmdDraw", "VkCommandBuffer"))

    assertFailsWith<IllegalArgumentException> { functionTableSource(VulkanFunctionOwner.Instance, functions) }
  }

  @Test
  fun `rules for functions that the core does not have are rejected`() {
    val functions = globalAndHiddenFunctions()

    checkFunctionRules(functions)
    assertFailsWith<IllegalStateException> { checkFunctionRules(functions.drop(1)) }
  }

  @Test
  fun `a function with an unknown kind of handle is rejected`() {
    val functions = globalAndHiddenFunctions() + function("vkNewSubmit", "VkNewQueue")

    val failure = assertFailsWith<IllegalStateException> { checkFunctionRules(functions) }
    assertContains(failure.message.orEmpty(), "[vkNewSubmit]")
  }

  private fun globalAndHiddenFunctions(): List<VulkanFunction> =
    listOf(
      function("vkCreateInstance", "VkInstanceCreateInfo"),
      function("vkEnumerateInstanceExtensionProperties", "char"),
      function("vkEnumerateInstanceLayerProperties", "uint32_t"),
      function("vkEnumerateInstanceVersion", "uint32_t"),
      function("vkGetInstanceProcAddr", "VkInstance"),
      function("vkGetDeviceProcAddr", "VkDevice"),
    )

  private fun function(name: String, firstParameterType: String, vararg variants: VulkanFunctionVariant) =
    VulkanFunction(name, firstParameterType, variants.toList())

  /** Returns the requirements of the alias `vkCmdBarrier2KHR` with these [extensions]. */
  private fun aliasVariants(vararg extensions: String): List<Set<String>> {
    val variants = registryWithBarrier(*extensions).coreFunctions().single().variants
    return variants.filter { it.name == "vkCmdBarrier2KHR" }.map { it.requirements }
  }

  private fun registryWithBarrier(vararg extensions: String): VulkanRegistry = registry(
    """
    <commands>$BARRIER<command name="vkCmdBarrier2KHR" alias="vkCmdBarrier2"/></commands>
    <feature api="vulkan" name="VK_VERSION_1_3" number="1.3">
      <require><command name="vkCmdBarrier2"/></require>
    </feature>
    <extensions>${extensions.joinToString("")}</extensions>
    """,
  )

  private fun extension(name: String, supported: String = "vulkan", depends: String? = null): String {
    val condition = depends?.let { """ depends="$it"""" }.orEmpty()
    return """
      <extension name="$name" supported="$supported">
        <require$condition><command name="vkCmdBarrier2KHR"/></require>
      </extension>
    """
  }
}
