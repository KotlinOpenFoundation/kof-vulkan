package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class StructSourceTest {

  private val struct = VulkanStruct("VkExtent2D", "1.0", isReturnedOnly = false, emptyList())
  private val property =
    StructProperty("width", "UInt", "0u", listOf("native.width = width"), "width", "Width */ in pixels")

  @Test
  fun `a struct is a data class with functions for copying`() {
    val source = structSource(struct, listOf(property))

    assertContains(source, "data class VulkanExtent2D(\n  val width: UInt = 0u,\n)")
    assertContains(
      source,
      "fun VulkanExtent2D.writeTo(native: VkExtent2D, scratch: ScratchBuffer) {\n  native.width = width\n}",
    )
    assertContains(source, "fun VkExtent2D.read(): VulkanExtent2D = VulkanExtent2D(\n  width = width,\n)")
  }

  @Test
  fun `a struct returned by Vulkan cannot be written`() {
    val source = structSource(struct.copy(isReturnedOnly = true), listOf(property))

    assertFalse("writeTo" in source)
  }

  @Test
  fun `a struct with a member that cannot be read has no function for reading`() {
    val source = structSource(struct, listOf(property, property.copy(name = "height", readExpression = null)))

    assertFalse(".read()" in source)
  }

  @Test
  fun `a struct returned by Vulkan must be readable`() {
    assertFailsWith<IllegalStateException> {
      structSource(struct.copy(isReturnedOnly = true), listOf(property.copy(readExpression = null)))
    }
  }

  @Test
  fun `arrays are compared by content`() {
    val data = StructProperty("data", "ByteArray", null, emptyList(), null, null)

    val source = structSource(struct, listOf(property, data))

    assertContains(source, "width == other.width &&\n      data.contentEquals(other.data)")
    assertContains(source, "listOf(width, data.contentHashCode()).hashCode()")
  }

  @Test
  fun `comments of members are escaped`() {
    assertContains(structSource(struct, listOf(property)), " * @param width Width *&#47; in pixels\n")
  }
}
