package io.github.kotlinopenfoundation.vulkan.generator

import org.xml.sax.SAXParseException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val LAYOUT_TYPE = """<type name="VkLayout" category="enum"/>"""
private const val LAYOUT_REQUIRED = """
  <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkLayout"/></require></feature>
"""

class VulkanRegistryTest {

  @Test
  fun `an enum has the constants of all core versions`() {
    val registry = registry(
      """
      <types>$LAYOUT_TYPE</types>
      <enums name="VkLayout" type="enum">
        <enum value="0" name="VK_LAYOUT_UNDEFINED" comment="Undefined contents"/>
      </enums>
      $LAYOUT_REQUIRED
      <feature api="vulkan,vulkansc" name="VK_VERSION_1_1" number="1.1">
        <require><enum extends="VkLayout" extnumber="118" offset="0" name="VK_LAYOUT_READ_ONLY"/></require>
      </feature>
      """,
    )

    val constants = listOf(
      VulkanConstant("VK_LAYOUT_UNDEFINED", VERSION_1_0, "Undefined contents"),
      VulkanConstant("VK_LAYOUT_READ_ONLY", CoreVersion("1.1"), null),
    )
    assertEquals(listOf(VulkanEnum("VkLayout", VERSION_1_0, constants, isSigned = false)), registry.enumTypes())
  }

  @Test
  fun `aliases and constants of extensions, Vulkan SC and other enums are left out`() {
    val registry = registry(
      """
      <types>$LAYOUT_TYPE</types>
      <enums name="VkLayout" type="enum">
        <enum value="0" name="VK_LAYOUT_UNDEFINED"/>
        <enum name="VK_LAYOUT_OLD_NAME" alias="VK_LAYOUT_UNDEFINED"/>
      </enums>
      $LAYOUT_REQUIRED
      <feature api="vulkan" name="VK_VERSION_1_1" number="1.1">
        <require><enum extends="VkOther" offset="0" name="VK_OTHER_VALUE"/></require>
      </feature>
      <feature api="vulkansc" name="VKSC_VERSION_1_0" number="1.0">
        <require><enum extends="VkLayout" offset="0" name="VK_LAYOUT_SAFETY_CRITICAL"/></require>
      </feature>
      <extensions>
        <extension name="VK_KHR_swapchain" number="2" supported="vulkan">
          <require><enum extends="VkLayout" offset="2" name="VK_LAYOUT_PRESENT_SRC_KHR"/></require>
        </extension>
      </extensions>
      """,
    )

    assertEquals(listOf("VK_LAYOUT_UNDEFINED"), registry.enumTypes().single().constants.map { it.name })
  }

  @Test
  fun `types that are not in the core or have no constants are left out`() {
    val registry = registry(
      """
      <types>
        <type name="VkPresentModeKHR" category="enum"/>
        <type name="VkExtent2D" category="struct"/>
      </types>
      <enums name="VkPresentModeKHR" type="enum"><enum value="0" name="VK_PRESENT_MODE_IMMEDIATE_KHR"/></enums>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
        <require><type name="VkExtent2D"/><type name="vk_platform"/></require>
      </feature>
      """,
    )

    assertEquals(emptyList(), registry.enumTypes())
  }

  @Test
  fun `an enum is signed if one of its constants has a negative value`() {
    val registry = registryWithLayout("""<enum value="-1" name="VK_LAYOUT_ERROR"/>""")

    assertEquals(listOf(true), registry.enumTypes().map { (it as VulkanEnum).isSigned })
  }

  @Test
  fun `an enum is signed if a constant with a negative offset is added`() {
    val registry = registryWithLayout(
      """<enum value="0" name="VK_LAYOUT_UNDEFINED"/>""",
      """
      <feature api="vulkan" name="VK_VERSION_1_1" number="1.1">
        <require><enum extends="VkLayout" offset="0" dir="-" name="VK_LAYOUT_ERROR"/></require>
      </feature>
      """,
    )

    assertEquals(listOf(true), registry.enumTypes().map { (it as VulkanEnum).isSigned })
  }

  @Test
  fun `flags include the constants of their bits`() {
    val registry = registry(
      """
      <types>
        <type requires="VkUsageFlagBits" category="bitmask">
          typedef <type>VkFlags</type> <name>VkUsageFlags</name>;
        </type>
        <type name="VkUsageFlagBits" category="enum"/>
      </types>
      <enums name="VkUsageFlagBits" type="bitmask"><enum bitpos="0" name="VK_USAGE_SRC_BIT"/></enums>
      <feature api="vulkan" name="VK_VERSION_1_1" number="1.1">
        <require><type name="VkUsageFlagBits"/><type name="VkUsageFlags"/></require>
      </feature>
      """,
    )

    val constants = listOf(VulkanConstant("VK_USAGE_SRC_BIT", CoreVersion("1.1"), null))
    val flags =
      VulkanFlags("VkUsageFlags", CoreVersion("1.1"), constants, is64Bit = false, bitsName = "VkUsageFlagBits")
    assertEquals(listOf(flags), registry.enumTypes())
  }

  @Test
  fun `flags can have 64 bits`() {
    val registry = registry(
      """
      <types>
        <type bitvalues="VkUsageFlagBits2" category="bitmask">
          typedef <type>VkFlags64</type> <name>VkUsageFlags2</name>;
        </type>
      </types>
      <enums name="VkUsageFlagBits2" type="bitmask" bitwidth="64"><enum bitpos="40" name="VK_USAGE_2_SRC_BIT"/></enums>
      <feature api="vulkan" name="VK_VERSION_1_3" number="1.3"><require><type name="VkUsageFlags2"/></require></feature>
      """,
    )

    val constants = listOf(VulkanConstant("VK_USAGE_2_SRC_BIT", CoreVersion("1.3"), null))
    val flags =
      VulkanFlags("VkUsageFlags2", CoreVersion("1.3"), constants, is64Bit = true, bitsName = "VkUsageFlagBits2")
    assertEquals(listOf(flags), registry.enumTypes())
  }

  @Test
  fun `reserved flags have no constants`() {
    val registry = registry(
      """
      <types><type category="bitmask">typedef <type>VkFlags</type> <name>VkDeviceCreateFlags</name>;</type></types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
        <require><type name="VkDeviceCreateFlags"/></require>
      </feature>
      """,
    )

    assertEquals(
      listOf(VulkanFlags("VkDeviceCreateFlags", VERSION_1_0, emptyList(), is64Bit = false, bitsName = null)),
      registry.enumTypes(),
    )
  }

  @Test
  fun `flags with an unknown value type are rejected`() {
    val registry = registry(
      """
      <types><type category="bitmask">typedef <type>VkFlags128</type> <name>VkUsageFlags</name>;</type></types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkUsageFlags"/></require></feature>
      """,
    )

    assertFailsWith<IllegalStateException> { registry.enumTypes() }
  }

  @Test
  fun `an enum without core constants is rejected`() {
    assertFailsWith<IllegalStateException> { registryWithLayout("").enumTypes() }
  }

  @Test
  fun `an enum whose constants are missing is rejected`() {
    val failure = assertFailsWith<IllegalStateException> {
      registry("<types>$LAYOUT_TYPE</types>$LAYOUT_REQUIRED").enumTypes()
    }

    assertEquals("The Vulkan registry has no constants for the type VkLayout", failure.message)
  }

  @Test
  fun `handles have the constant of their object type`() {
    val registry = registry(
      """
      <types>
        <type category="handle" objtypeenum="VK_OBJECT_TYPE_DEVICE">
          <type>VK_DEFINE_HANDLE</type>(<name>VkDevice</name>)
        </type>
        <type category="handle" parent="VkDevice" objtypeenum="VK_OBJECT_TYPE_PRIVATE_DATA_SLOT">
          <type>VK_DEFINE_NON_DISPATCHABLE_HANDLE</type>(<name>VkPrivateDataSlot</name>)
        </type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkDevice"/></require></feature>
      <feature api="vulkan" name="VK_VERSION_1_3" number="1.3">
        <require><type name="VkPrivateDataSlot"/></require>
      </feature>
      """,
    )

    val expected = listOf(
      VulkanHandle("VkDevice", VERSION_1_0, "VK_OBJECT_TYPE_DEVICE", isDispatchable = true),
      VulkanHandle("VkPrivateDataSlot", CoreVersion("1.3"), "VK_OBJECT_TYPE_PRIVATE_DATA_SLOT", isDispatchable = false),
    )
    assertEquals(expected, registry.handles())
  }

  @Test
  fun `a handle defined with an unknown macro is rejected`() {
    val registry = registry(
      """
      <types>
        <type category="handle" objtypeenum="VK_OBJECT_TYPE_DEVICE"><type>VK_OTHER</type>(<name>VkDevice</name>)</type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkDevice"/></require></feature>
      """,
    )

    assertFailsWith<IllegalStateException> { registry.handles() }
  }

  @Test
  fun `the members of a struct have the properties of their declaration`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkInfo">
          <member><type>uint32_t</type> <name>count</name><comment>Number of *names[]</comment></member>
          <member optional="true" len="null-terminated">const <type>char</type>* <name>pName</name></member>
          <member len="count,null-terminated">const <type>char</type>* const* <name>ppNames</name></member>
          <member optional="false,true"><type>float</type> <name>range</name>[2]</member>
          <member><type>uint8_t</type> <name>uuid</name>[<enum>VK_UUID_SIZE</enum>]</member>
          <member noautovalidity="true"><type>VkBuffer</type> <name>buffer</name></member>
          <member api="vulkansc"><type>uint32_t</type> <name>safetyCritical</name></member>
        </type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_1" number="1.1"><require><type name="VkInfo"/></require></feature>
      """,
    )

    val members = listOf(
      VulkanMember("count", "uint32_t", comment = "Number of *names[]"),
      VulkanMember("pName", "char", isPointer = true, length = "null-terminated", isOptional = true),
      VulkanMember("ppNames", "char", isPointer = true, length = "count"),
      VulkanMember("range", "float", arraySize = "2", areElementsOptional = true),
      VulkanMember("uuid", "uint8_t", arraySize = "VK_UUID_SIZE"),
      VulkanMember("buffer", "VkBuffer", hasOwnRules = true),
    )
    val struct = VulkanStruct("VkInfo", CoreVersion("1.1"), isReturnedOnly = false, members)
    assertEquals(listOf(struct), registry.structs())
  }

  @Test
  fun `the chain of a struct is not part of its members`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkOutput" returnedonly="true">
          <member values="VK_STRUCTURE_TYPE_OUTPUT"><type>VkStructureType</type> <name>sType</name></member>
          <member optional="true"><type>void</type>* <name>pNext</name></member>
          <member><type>VkResult</type>* <name>pResult</name></member>
        </type>
        <type category="struct" name="VkInput" structextends="VkOutput,VkOther">
          <member values="VK_STRUCTURE_TYPE_INPUT"><type>VkStructureType</type> <name>sType</name></member>
          <member optional="true">const <type>void</type>* <name>pNext</name></member>
        </type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
        <require><type name="VkOutput"/><type name="VkInput"/></require>
      </feature>
      """,
    )

    val (output, input) = registry.structs()

    assertEquals(VulkanChain("VK_STRUCTURE_TYPE_OUTPUT", isFilledByVulkan = true, isExtensible = true), output.chain)
    assertEquals(
      listOf(VulkanMember("pResult", "VkResult", isPointer = true, isWrittenByVulkan = true)),
      output.members,
    )
    assertEquals(VulkanChain("VK_STRUCTURE_TYPE_INPUT", extendedStructs = listOf("VkOutput", "VkOther")), input.chain)
    assertEquals(emptyList(), input.members)
  }

  @Test
  fun `a struct with lists that Vulkan fills is a returned struct`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkOutput">
          <member values="VK_STRUCTURE_TYPE_OUTPUT"><type>VkStructureType</type> <name>sType</name></member>
          <member optional="true"><type>void</type>* <name>pNext</name></member>
          <member><type>uint32_t</type> <name>count</name></member>
          <member len="count"><type>VkFormat</type>* <name>pFormats</name></member>
        </type>
        <type category="struct" name="VkInput">
          <member values="VK_STRUCTURE_TYPE_INPUT"><type>VkStructureType</type> <name>sType</name></member>
          <member optional="true">const <type>void</type>* <name>pNext</name></member>
          <member><type>void</type>* <name>pHostPointer</name></member>
        </type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
        <require><type name="VkOutput"/><type name="VkInput"/></require>
      </feature>
      """,
    )

    val (output, input) = registry.structs()

    assertEquals(true, output.isReturnedOnly)
    assertEquals(false, input.isReturnedOnly)
  }

  @Test
  fun `a struct is extensible if only an extension extends it`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkInput">
          <member values="VK_STRUCTURE_TYPE_INPUT"><type>VkStructureType</type> <name>sType</name></member>
          <member optional="true">const <type>void</type>* <name>pNext</name></member>
        </type>
        <type category="struct" name="VkInputEXT" structextends="VkInput"/>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkInput"/></require></feature>
      """,
    )

    assertEquals(true, registry.structs().single().chain?.isExtensible)
  }

  @Test
  fun `aliases of structs and unions are left out`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkOldName" alias="VkNewName"/>
        <type category="union" name="VkClearValue"/>
        <type category="struct" name="VkMemoryHeap" returnedonly="true"/>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
        <require><type name="VkOldName"/><type name="VkClearValue"/><type name="VkMemoryHeap"/></require>
      </feature>
      """,
    )

    assertEquals(
      listOf(VulkanStruct("VkMemoryHeap", VERSION_1_0, isReturnedOnly = true, emptyList())),
      registry.structs(),
    )
  }

  @Test
  fun `a name that is not an identifier is rejected`() {
    val registry = registryWithLayout("""<enum value="0" name="VK_A) + run("/>""")

    assertFailsWith<IllegalArgumentException> { registry.enumTypes() }
  }

  @Test
  fun `a version that is not a number is rejected`() {
    val feature = """<feature api="vulkan" name="VK_VERSION_1_0" number="1.0 */ val injected = run() /*"/>"""

    assertFailsWith<IllegalArgumentException> { registry(feature) }
  }

  @Test
  fun `several lists of constants for a type are rejected`() {
    assertFailsWith<IllegalStateException> {
      registry("""<enums name="VkLayout" type="enum"/><enums name="VkLayout" type="enum"/>""")
    }
  }

  @Test
  fun `the elements of a list can be optional`() {
    val registry = registry(
      """
      <types>
        <type category="struct" name="VkLists">
          <member><type>uint32_t</type> <name>count</name></member>
          <member len="count" optional="false,true">const <type>VkBuffer</type>* <name>pElements</name></member>
          <member len="count" optional="true,false">const <type>VkBuffer</type>* <name>pList</name></member>
        </type>
      </types>
      <feature api="vulkan" name="VK_VERSION_1_0" number="1.0"><require><type name="VkLists"/></require></feature>
      """,
    )

    val (count, elements, list) = registry.structs().single().members

    assertEquals(listOf(false, false, true), listOf(count, elements, list).map { it.isOptional })
    assertEquals(listOf(false, true, false), listOf(count, elements, list).map { it.areElementsOptional })
  }

  @Test
  fun `a document type, which could include other files, is rejected`() {
    assertFailsWith<SAXParseException> {
      readRegistry("""<!DOCTYPE registry [<!ENTITY file SYSTEM "file:///etc/hosts">]><registry>&file;</registry>""")
    }
  }

  private fun registryWithLayout(constants: String, features: String = ""): VulkanRegistry = registry(
    """
    <types>$LAYOUT_TYPE</types>
    <enums name="VkLayout" type="enum">$constants</enums>
    $LAYOUT_REQUIRED
    $features
    """,
  )
}
