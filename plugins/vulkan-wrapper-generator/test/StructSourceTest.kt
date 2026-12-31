package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class StructSourceTest {

  private val struct = VulkanStruct("VkExtent2D", VERSION_1_0, isReturnedOnly = false, emptyList())
  private val property =
    StructProperty("width", "UInt", "0u", listOf("native.width = width"), "width", "Width */ in pixels")

  private val input = VulkanStruct(
    "VkInput", VERSION_1_0, isReturnedOnly = false, emptyList(),
    VulkanChain("VK_STRUCTURE_TYPE_INPUT", isExtensible = true),
  )
  private val output = VulkanStruct(
    "VkOutput", VERSION_1_0, isReturnedOnly = true, emptyList(),
    VulkanChain("VK_STRUCTURE_TYPE_OUTPUT", isFilledByVulkan = true, isExtensible = true),
  )
  private val extension = VulkanStruct(
    "VkExtension", VERSION_1_0, isReturnedOnly = false, emptyList(), VulkanChain("VK_STRUCTURE_TYPE_EXTENSION"),
  )

  @Test
  fun `a struct is a data class with functions for copying`() {
    val source = structSource(struct, listOf(property), isReadable = true)

    assertContains(source, "data class VulkanExtent2D(\n  val width: UInt = 0u,\n)")
    assertContains(
      source,
      "fun VulkanExtent2D.writeTo(native: VkExtent2D, scratch: ScratchBuffer) {\n  native.width = width\n}",
    )
    assertContains(source, "fun VkExtent2D.read(): VulkanExtent2D = VulkanExtent2D(\n  width = width,\n)")
  }

  @Test
  fun `a struct returned by Vulkan cannot be written`() {
    val source = structSource(struct.copy(isReturnedOnly = true), listOf(property), isReadable = true)

    assertFalse("writeTo" in source)
  }

  @Test
  fun `a struct with a member that cannot be read has no function for reading`() {
    val source = structSource(struct, listOf(property.copy(readExpression = null)), isReadable = false)

    assertFalse(".read()" in source)
  }

  @Test
  fun `a struct returned by Vulkan must be readable`() {
    assertFailsWith<IllegalStateException> {
      structSource(struct.copy(isReturnedOnly = true), emptyList(), isReadable = false)
    }
  }

  @Test
  fun `arrays are compared by content`() {
    val data = StructProperty("data", "ByteArray", null, emptyList(), null, null)

    val source = structSource(struct, listOf(property, data), isReadable = false)

    assertContains(source, "width == other.width &&\n      data.contentEquals(other.data)")
    assertContains(source, "listOf(width, data.contentHashCode()).hashCode()")
  }

  @Test
  fun `comments of members are escaped`() {
    val source = structSource(struct, listOf(property), isReadable = true)

    assertContains(source, " * @param width Width *&#47; in pixels\n")
  }

  @Test
  fun `a struct that can be extended has a chain`() {
    val source = structSource(input, listOf(property), isReadable = false)

    assertContains(source, "  val next: List<VulkanInputExtension> = emptyList(),\n)")
    assertContains(source, "  native.sType = VK_STRUCTURE_TYPE_INPUT\n")
    assertContains(source, "  native.pNext = scratch.writeChain(next)\n")
  }

  @Test
  fun `a struct without structs that extend it has only a type`() {
    val source = structSource(extension, listOf(property), isReadable = false)

    assertContains(source, "native.sType = VK_STRUCTURE_TYPE_EXTENSION")
    assertFalse("next" in source)
  }

  @Test
  fun `a struct in the chain of a struct for Vulkan is written`() {
    val source = structSource(extension, listOf(property), isReadable = false, extendedStructs = listOf(input))

    assertContains(source, ") : VulkanInputExtension {")
    assertContains(source, "override fun writeChainElement(scratch: ScratchBuffer)")
    assertFalse("companion object" in source)
  }

  @Test
  fun `a struct in the chain of a struct filled by Vulkan has a key and is not written`() {
    val source = structSource(extension, listOf(property), isReadable = true, extendedStructs = listOf(output))

    assertContains(source, ") : VulkanOutputExtension {")
    assertContains(source, "companion object : VulkanChainKey<VulkanExtension> {")
    assertFalse("writeChainElement" in source)
  }

  @Test
  fun `a struct filled by Vulkan is prepared and read with the keys of its chain`() {
    val source = structSource(output, listOf(property), isReadable = true)
    val keys = "keys: List<VulkanChainKey<VulkanOutputExtension>> = emptyList()"

    assertContains(source, "  val next: List<VulkanOutputExtension>,\n)")
    assertContains(source, "operator fun <T : VulkanOutputExtension> get(key: VulkanChainKey<T>): T")
    assertContains(source, "fun VkOutput.prepareForReading(scratch: ScratchBuffer, $keys)")
    assertContains(source, "fun VkOutput.read($keys): VulkanOutput")
    assertContains(source, "  next = readChain(keys, pNext),\n")
  }

  @Test
  fun `a struct with lists filled by Vulkan needs a second call`() {
    val list = property.copy(allocateStatement = "pWidths = scratch.allocateList(widthCount)")
    val source = structSource(extension, listOf(list), isReadable = true, extendedStructs = listOf(output))

    assertContains(
      source,
      "fun VkExtension.allocateLists(scratch: ScratchBuffer) {\n  pWidths = scratch.allocateList(widthCount)\n}",
    )
    assertContains(source, "    override fun allocateLists(native: CPointer<VkBaseOutStructure>, scratch")
  }

  @Test
  fun `a struct with a native pointer needs an opt-in`() {
    val pointer = StructProperty("data", NATIVE_POINTER, null, listOf("native.pData = data"), null, null)

    val source = structSource(struct, listOf(pointer), isReadable = false)

    assertContains(source, "\nclass VulkanExtent2D @VulkanNativeInterop constructor(\n")
    assertContains(source, "  @property:VulkanNativeInterop val data: COpaquePointer,\n")
  }

  @Test
  fun `a struct with a native pointer has the functions of a data class except copying`() {
    val pointer = StructProperty("data", NATIVE_POINTER, null, listOf("native.pData = data"), null, null)

    val source = structSource(struct, listOf(pointer, property), isReadable = false)

    assertContains(source, "data == other.data &&\n      width == other.width")
    assertContains(source, "override fun hashCode(): Int = listOf(data, width).hashCode()")
    assertContains(source, "override fun toString(): String = \"VulkanExtent2D(data=\$data, width=\$width)\"\n")
  }

  @Test
  fun `a struct returned by Vulkan cannot extend a struct for Vulkan`() {
    assertFailsWith<IllegalStateException> {
      structSource(output, listOf(property), isReadable = true, extendedStructs = listOf(input))
    }
  }

  @Test
  fun `the generated code has no trailing spaces`() {
    val source = structSource(extension, listOf(property), isReadable = true, extendedStructs = listOf(input, output))

    assertFalse(source.lines().any { it.endsWith(" ") })
  }
}
