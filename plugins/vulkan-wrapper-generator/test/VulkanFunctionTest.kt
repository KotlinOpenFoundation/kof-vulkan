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

    val function = registry.functions().single()
    assertEquals("vkCmdBarrier2", function.name)
    assertEquals(CoreVersion("1.3"), function.origin)
    assertEquals(VulkanFunctionOwner.Device, function.owner)
    assertEquals(listOf(VulkanFunctionVariant("vkCmdBarrier2", setOf("VK_VERSION_1_3"))), function.variants)
  }

  @Test
  fun `a function has its result and its parameters`() {
    val function = coreFunction(
      """
      <command successcodes="VK_SUCCESS,VK_TIMEOUT" errorcodes="VK_ERROR_DEVICE_LOST">
        <proto><type>VkResult</type> <name>vkWait</name></proto>
        <param><type>VkDevice</type> <name>device</name></param>
        <param><type>uint32_t</type> <name>fenceCount</name></param>
        <param len="fenceCount">const <type>VkFence</type>* <name>pFences</name></param>
        <param><type>uint64_t</type>* <name>pValue</name></param>
      </command>
      """,
    )

    assertEquals("VkResult", function.returnType)
    assertEquals(listOf("VK_SUCCESS", "VK_TIMEOUT"), function.successCodes)
    assertEquals(listOf("VK_ERROR_DEVICE_LOST"), function.errorCodes)
    assertEquals(
      listOf(
        VulkanMember("device", "VkDevice"),
        VulkanMember("fenceCount", "uint32_t"),
        VulkanMember("pFences", "VkFence", isPointer = true, length = "fenceCount"),
        VulkanMember("pValue", "uint64_t", isPointer = true, isWrittenByVulkan = true),
      ),
      function.parameters,
    )
  }

  @Test
  fun `a function has the objects that other threads must not use`() {
    val function = coreFunction(
      """
      <command>
        <proto><type>void</type> <name>vkWait</name></proto>
        <param externsync="true"><type>VkDevice</type> <name>device</name></param>
        <param externsync="maybe"><type>VkFence</type> <name>fence</name></param>
        <param externsync="maybe:pWrites[].dstSet"><type>VkWrite</type> <name>pWrites</name></param>
        <param externsync="false"><type>VkEvent</type> <name>event</name></param>
        <param><type>VkBuffer</type> <name>buffer</name></param>
        <implicitexternsyncparams><param>all sname:VkQueue objects</param></implicitexternsyncparams>
      </command>
      """,
    )

    assertEquals(
      listOf("device", "maybe:fence", "maybe:pWrites[].dstSet", "all sname:VkQueue objects"),
      function.synchronizedObjects,
    )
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

    assertFailsWith<IllegalStateException> { registry.functions() }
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

    val functions = listOf(function("vkCmdBarrier2", "VkCommandBuffer", *variants))

    val source = functionTableSource(VulkanFeature.Core, VulkanFunctionOwner.Device, functions)

    assertContains(source, "class VulkanDeviceFunctions(val source: VulkanFunctionSource) {\n")
    assertContains(source, "  val vkCmdBarrier2: PFN_vkCmdBarrier2? = source.find(\"vkCmdBarrier2\")?.reinterpret()\n")
    assertContains(source, "  companion object : VulkanFunctionTable<VulkanDeviceFunctions> {\n")
    assertContains(
      source,
      "      \"vkCmdBarrier2\" to listOf(\n" +
        "        VulkanFunctionVariant(\"vkCmdBarrier2\", \"VK_VERSION_1_3\"),\n" +
        "        VulkanFunctionVariant(\"vkCmdBarrier2KHR\", \"VK_KHR_push\", \"VK_VERSION_1_1\"),\n",
    )
  }

  @Test
  fun `a table with functions of another handle is rejected`() {
    val functions = listOf(function("vkCmdDraw", "VkCommandBuffer"))

    assertFailsWith<IllegalArgumentException> {
      functionTableSource(VulkanFeature.Core, VulkanFunctionOwner.Instance, functions)
    }
  }

  @Test
  fun `rules for functions that the core does not have are rejected`() {
    val functions = functionsWithRules()

    checkFunctionRules(functions)
    assertFailsWith<IllegalStateException> { checkFunctionRules(functions.drop(1)) }
  }

  @Test
  fun `a function with an unknown kind of handle is rejected`() {
    val functions = functionsWithRules() + function("vkNewSubmit", "VkNewQueue")

    val failure = assertFailsWith<IllegalStateException> { checkFunctionRules(functions) }
    assertContains(failure.message.orEmpty(), "[vkNewSubmit]")
  }

  /** Returns all functions for which there are rules. */
  private fun functionsWithRules(): List<VulkanFunction> {
    val global = listOf(
      function("vkCreateInstance", "VkInstanceCreateInfo"),
      function("vkEnumerateInstanceExtensionProperties", "char"),
      function("vkEnumerateInstanceLayerProperties", "uint32_t"),
      function("vkEnumerateInstanceVersion", "uint32_t"),
    )
    val names = hiddenFunctions + handWrittenFunctions + functionComments.keys
    return global + (names - global.map { it.name }.toSet()).map { function(it, "VkDevice") }
  }

  private fun function(name: String, firstParameterType: String, vararg variants: VulkanFunctionVariant) =
    VulkanFunction(
      name,
      VERSION_1_0,
      "void",
      listOf(VulkanMember("first", firstParameterType)),
      variants.toList(),
    )

  /** Returns the function `vkWait` with this definition. */
  private fun coreFunction(definition: String): VulkanFunction = registry(
    """
    <commands>$definition</commands>
    <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><command name="vkWait"/></require></feature>
    """,
  ).functions().single()

  /** Returns the requirements of the alias `vkCmdBarrier2KHR` with these [extensions]. */
  private fun aliasVariants(vararg extensions: String): List<Set<String>> {
    val variants = registryWithBarrier(*extensions).functions().single().variants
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
