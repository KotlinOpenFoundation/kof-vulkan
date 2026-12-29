package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StructMemberMapperTest {

  private val layout = VulkanEnum(
    "VkImageLayout", "1.0", listOf(VulkanConstant("VK_IMAGE_LAYOUT_UNDEFINED", "1.0", null)), isSigned = false,
  )
  private val sampleCount =
    VulkanFlags("VkSampleCountFlags", "1.0", emptyList(), is64Bit = false, bitsName = "VkSampleCountFlagBits")
  private val buffer = VulkanHandle("VkBuffer", "1.0", "VK_OBJECT_TYPE_BUFFER", isDispatchable = false)
  private val queue = VulkanHandle("VkQueue", "1.0", "VK_OBJECT_TYPE_QUEUE", isDispatchable = true)
  private val extent = struct("VkExtent2D", VulkanMember("width", "uint32_t"))

  private val mapper = mapperFor(extent)

  @Test
  fun `a number keeps its value`() {
    val property = propertyOf(VulkanMember("size", "VkDeviceSize"))

    assertEquals(StructProperty("size", "ULong", null, "native.size = size", "size", null), property)
  }

  @Test
  fun `an optional number has the default zero`() {
    assertEquals("0u", propertyOf(VulkanMember("count", "uint32_t", isOptional = true)).defaultValue)
  }

  @Test
  fun `a boolean is false by default`() {
    val property = propertyOf(VulkanMember("enable", "VkBool32"))

    val expected =
      StructProperty("enable", "Boolean", "false", "native.enable = if (enable) 1u else 0u", "enable != 0u", null)
    assertEquals(expected, property)
  }

  @Test
  fun `an enum is converted to its value class`() {
    val property = propertyOf(VulkanMember("layout", "VkImageLayout"))

    val expected = StructProperty(
      "layout", "VulkanImageLayout", null, "native.layout = layout.vulkanValue", "VulkanImageLayout(layout)", null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `a single flag has the type of all flags`() {
    assertEquals("VulkanSampleCountFlags", propertyOf(VulkanMember("samples", "VkSampleCountFlagBits")).type)
  }

  @Test
  fun `optional flags are empty by default`() {
    val property = propertyOf(VulkanMember("samples", "VkSampleCountFlags", isOptional = true))

    assertEquals("VulkanSampleCountFlags.None", property.defaultValue)
  }

  @Test
  fun `an optional enum without a rule is rejected`() {
    assertFailsWith<IllegalStateException> {
      propertyOf(VulkanMember("layout", "VkImageLayout", isOptional = true))
    }
  }

  @Test
  fun `a handle must not be null`() {
    val property = propertyOf(VulkanMember("buffer", "VkBuffer"))

    assertEquals("VulkanBufferHandle", property.type)
    assertNull(property.defaultValue)
    assertEquals("native.buffer = buffer.nativePointer", property.writeStatement)
    assertEquals(
      "VulkanBufferHandle(checkNotNull(buffer) { \"Vulkan returned no buffer in VkOuter\" })",
      property.readExpression,
    )
  }

  @Test
  fun `an optional handle is nullable`() {
    val property = propertyOf(VulkanMember("buffer", "VkBuffer", isOptional = true))

    val expected = StructProperty(
      "buffer", "VulkanBufferHandle?", "null", "native.buffer = buffer?.nativePointer",
      "buffer?.let(::VulkanBufferHandle)", null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `a handle with own rules needs a decision whether it is nullable`() {
    assertFailsWith<IllegalStateException> { propertyOf(VulkanMember("buffer", "VkBuffer", hasOwnRules = true)) }
  }

  @Test
  fun `a struct in a struct is copied in place`() {
    val property = propertyOf(VulkanMember("extent", "VkExtent2D"))

    assertEquals(
      StructProperty("extent", "VulkanExtent2D", null, "extent.writeTo(native.extent)", "extent.read()", null),
      property,
    )
  }

  @Test
  fun `the rules of the generator apply to their members`() {
    val dependency = struct(
      "VkSubpassDependency",
      VulkanMember("srcSubpass", "uint32_t"),
      VulkanMember("srcStageMask", "VkSampleCountFlags", isOptional = true),
    )
    val image = struct("VkDescriptorImageInfo", VulkanMember("imageLayout", "VkImageLayout", hasOwnRules = true))

    val (subpass, stageMask) = mapper.propertiesOf(dependency)

    assertEquals("VulkanSubpassIndex", subpass.type)
    assertNull(stageMask.defaultValue)
    assertEquals("VulkanImageLayout.Undefined", mapper.propertiesOf(image).single().defaultValue)
  }

  @Test
  fun `structs returned by Vulkan have no default values`() {
    val returned = struct("VkReturned", VulkanMember("supported", "VkBool32")).copy(isReturnedOnly = true)

    assertNull(mapper.propertiesOf(returned).single().defaultValue)
  }

  @Test
  fun `pointers, arrays, dispatchable handles and unknown types are not supported`() {
    val unsupported = listOf(
      VulkanMember("pointer", "uint32_t", isPointer = true),
      VulkanMember("array", "uint32_t", isArray = true),
      VulkanMember("queue", "VkQueue"),
      VulkanMember("value", "VkClearValue"),
    )

    unsupported.forEach { assertFalse(mapper.isSupported(struct("VkOuter", it)), it.name) }
  }

  @Test
  fun `a struct is supported only if its nested structs are`() {
    val unsupported = struct("VkInner", VulkanMember("pointer", "uint32_t", isPointer = true))
    val mapper = mapperFor(extent, unsupported)

    assertTrue(mapper.isSupported(struct("VkOuter", VulkanMember("extent", "VkExtent2D"))))
    assertFalse(mapper.isSupported(struct("VkOuter", VulkanMember("inner", "VkInner"))))
  }

  @Test
  fun `a rule for an unknown member is rejected`() {
    assertFailsWith<IllegalStateException> { checkStructMemberRules(listOf(extent)) }
  }

  private fun propertyOf(member: VulkanMember): StructProperty =
    mapper.propertiesOf(struct("VkOuter", member)).single()

  private fun mapperFor(vararg structs: VulkanStruct) =
    StructMemberMapper(listOf(layout, sampleCount), listOf(buffer, queue), structs.toList())

  private fun struct(name: String, vararg members: VulkanMember) =
    VulkanStruct(name, "1.0", isReturnedOnly = false, members.toList())
}
