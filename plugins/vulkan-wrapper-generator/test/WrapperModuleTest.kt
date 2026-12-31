package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** A core with one device function, and an extension that adds to it in all possible ways. */
private const val DEBUG_REGISTRY = """
  <types>
    <type category="handle" objtypeenum="VK_OBJECT_TYPE_DEVICE">
      <type>VK_DEFINE_HANDLE</type>(<name>VkDevice</name>)
    </type>
    <type category="handle" objtypeenum="VK_OBJECT_TYPE_MESSENGER_EXT">
      <type>VK_DEFINE_NON_DISPATCHABLE_HANDLE</type>(<name>VkMessengerEXT</name>)
    </type>
    <type name="VkObjectType" category="enum"/>
    <type name="VkResult" category="enum"/>
    <type category="struct" name="VkSamplerInfo">
      <member values="VK_STRUCTURE_TYPE_SAMPLER"><type>VkStructureType</type> <name>sType</name></member>
      <member>const <type>void</type>* <name>pNext</name></member>
    </type>
    <type category="struct" name="VkLabelEXT" structextends="VkSamplerInfo">
      <member values="VK_STRUCTURE_TYPE_LABEL_EXT"><type>VkStructureType</type> <name>sType</name></member>
      <member>const <type>void</type>* <name>pNext</name></member>
      <member><type>uint32_t</type> <name>number</name></member>
    </type>
  </types>
  <enums name="VkObjectType" type="enum"><enum value="0" name="VK_OBJECT_TYPE_DEVICE"/></enums>
  <enums name="VkResult" type="enum"><enum value="0" name="VK_SUCCESS"/></enums>
  <commands>
    <command>
      <proto><type>void</type> <name>vkWait</name></proto>
      <param><type>VkDevice</type> <name>device</name></param>
    </command>
    <command>
      <proto><type>void</type> <name>vkSetLabelEXT</name></proto>
      <param><type>VkDevice</type> <name>device</name></param>
      <param>const <type>VkLabelEXT</type>* <name>pLabel</name></param>
    </command>
  </commands>
  <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
    <require>
      <type name="VkDevice"/><type name="VkObjectType"/><type name="VkResult"/><type name="VkSamplerInfo"/>
      <command name="vkWait"/>
      <enum name="VK_WHOLE_SIZE"/>
    </require>
  </feature>
  <extensions>
    <extension name="VK_EXT_debug_utils" supported="vulkan">
      <require>
        <enum value="&quot;VK_EXT_debug_utils&quot;" name="VK_EXT_DEBUG_UTILS_EXTENSION_NAME"/>
        <enum offset="0" extends="VkObjectType" name="VK_OBJECT_TYPE_MESSENGER_EXT"/>
        <type name="VkMessengerEXT"/><type name="VkLabelEXT"/>
        <command name="vkSetLabelEXT"/>
      </require>
      <require depends="VK_VERSION_1_1"><enum name="VK_WITH_VERSION"/></require>
      <require depends="VK_KHR_portability_enumeration"><enum name="VK_WITH_CORE_EXTENSION"/></require>
      <require depends="VK_KHR_other"><enum name="VK_WITH_OTHER_EXTENSION"/></require>
      <require depends="VK_KHR_other,VK_VERSION_1_1"><enum name="VK_WITH_ALTERNATIVE"/></require>
    </extension>
    <extension name="VK_KHR_other" supported="vulkan"><require><enum name="VK_OTHER"/></require></extension>
  </extensions>
"""

class WrapperModuleTest {

  private val registry = registry(DEBUG_REGISTRY)
  private val core = wrapperModuleOf(registry, VulkanFeature.Core)
  private val debug = wrapperModuleOf(registry, VulkanFeature.Debug)

  @Test
  fun `the core has nothing of an extension of another module`() {
    assertEquals(emptyList(), core.handles)
    assertEquals(listOf("VkSamplerInfo"), core.structs.map { it.struct.name })
    assertEquals(listOf("vkWait"), core.functions.map { it.function.name })
    assertEquals(emptyList(), core.addedConstants)
    assertEquals(setOf("VK_WHOLE_SIZE"), core.constantNames)
  }

  @Test
  fun `the module of an extension has only what the extension adds`() {
    assertEquals(emptyList(), debug.enumTypes)
    assertEquals(listOf("VkObjectType"), debug.addedConstants.map { it.name })
    assertEquals(listOf("VkMessengerEXT"), debug.handles.map { it.name })
    assertEquals(listOf("VkLabelEXT"), debug.structs.map { it.struct.name })
    assertEquals(listOf("vkSetLabelEXT"), debug.functions.map { it.function.name })
  }

  @Test
  fun `parts of an extension that need another one are left out`() {
    assertEquals(
      setOf(
        "VK_EXT_DEBUG_UTILS_EXTENSION_NAME",
        "VK_WITH_VERSION",
        "VK_WITH_CORE_EXTENSION",
        "VK_WITH_ALTERNATIVE",
      ),
      debug.constantNames,
    )
  }

  @Test
  fun `the origin has all that a part of an extension needs`() {
    val label = """<type name="VkLabelEXT"/>"""
    val xml = DEBUG_REGISTRY.replace(label, "")
      .replace("""<require depends="VK_VERSION_1_1">""", """<require depends="VK_VERSION_1_1">$label""")
      .replace("""<enum name="VK_OTHER"/>""", label)

    val module = wrapperModuleOf(registry(xml), VulkanFeature.Debug)

    assertEquals("@since `VK_EXT_debug_utils`", module.handles.single().origin.sinceTag)
    assertEquals(
      "@since `VK_EXT_debug_utils` with Vulkan 1.1, or `VK_KHR_other`",
      module.structs.single().struct.origin.sinceTag,
    )
  }

  @Test
  fun `parts that are left out are in the report`() {
    val report = apiReport(debug, moduleSources(debug, usableEnumTypes(VulkanFeature.Debug)))

    val title = "parts of extensions left out, as they need extensions of other modules"
    assertContains(report, "$title\n  VK_EXT_debug_utils with VK_KHR_other: VK_WITH_OTHER_EXTENSION\n\n")
  }

  @Test
  fun `the core knows the names of constants of other modules`() {
    val source = moduleSources(core, usableEnumTypes(VulkanFeature.Core)).getValue("VulkanObjectType")

    assertContains(source, "    VK_OBJECT_TYPE_MESSENGER_EXT -> \"MessengerEXT\"\n")
    assertFalse("val MessengerEXT" in source)
  }

  @Test
  fun `types of different modules with the same name are rejected`() {
    val constants = """<enums name="VkResultKHR" type="enum"><enum value="0" name="VK_RESULT_LOST_KHR"/></enums>"""
    val xml = DEBUG_REGISTRY
      .replace("<types>", """<types><type name="VkResultKHR" category="enum"/>""")
      .replace("</types>", "</types>$constants")
      .replace("""<type name="VkMessengerEXT"/>""", """<type name="VkResultKHR"/>""")
    val features = VulkanFeature.entries.toSet()

    checkUniqueNames(registry.limitedTo(features))
    val failure =
      assertFailsWith<IllegalStateException> { checkUniqueNames(registry(xml).limitedTo(features)) }
    assertContains(failure.message.orEmpty(), "[VulkanResult]")
  }

  @Test
  fun `a struct of an extension extends one of the core`() {
    val sources = moduleSources(debug, usableEnumTypes(VulkanFeature.Debug))

    assertContains(sources.getValue("VulkanLabelEXT"), ") : VulkanSamplerInfoExtension {")
    assertContains(sources.getValue("VulkanLabelEXT"), " * @since `VK_EXT_debug_utils`\n")
  }

  @Test
  fun `only the core has the interfaces for chains`() {
    val interfaceName = "VulkanSamplerInfoExtension"

    assertContains(moduleSources(core, usableEnumTypes(VulkanFeature.Core)), interfaceName)
    assertFalse(interfaceName in moduleSources(debug, usableEnumTypes(VulkanFeature.Debug)))
  }

  @Test
  fun `the module of an extension has its own function table`() {
    val sources = moduleSources(debug, usableEnumTypes(VulkanFeature.Debug))

    val table = sources.getValue("VulkanDebugDeviceFunctions")
    assertContains(table, "VulkanFunctionVariant(\"vkSetLabelEXT\", \"VK_EXT_debug_utils\")")
    assertContains(
      sources.getValue("deviceFunctions"),
      "  val functions = device.functionsOf(VulkanDebugDeviceFunctions)\n",
    )
    assertFalse("VulkanDebugInstanceFunctions" in sources)
  }

  @Test
  fun `a handle of an extension has the constant of the extension`() {
    val source = moduleSources(debug, usableEnumTypes(VulkanFeature.Debug)).getValue("VulkanMessengerEXTHandle")

    assertContains(source, "VulkanObjectType.MessengerEXT\n")
    assertContains(source, "import io.github.kotlinopenfoundation.vulkan.wrapper.enums.*\n")
  }

  @Test
  fun `the report lists the constants that a module adds`() {
    val report = apiReport(debug, moduleSources(debug, usableEnumTypes(VulkanFeature.Debug)))

    assertContains(report, "added to VkObjectType\n  MessengerEXT = VK_OBJECT_TYPE_MESSENGER_EXT\n\n")
  }

  @Test
  fun `an unknown feature is rejected`() {
    assertEquals(VulkanFeature.Debug, vulkanFeatureOf("debug"))

    val failure = assertFailsWith<IllegalArgumentException> { vulkanFeatureOf("debugging") }
    assertContains(failure.message.orEmpty(), "'debugging'")
  }

  private fun usableEnumTypes(feature: VulkanFeature): List<VulkanEnumType> =
    registry.limitedTo(setOf(VulkanFeature.Core, feature)).enumTypes()
}
