@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VulkanMappedMemoryTest {

  @Test
  fun `arrays are copied to and from the offset`() = withMappedMemory(32) { mapped ->
    mapped.write(byteArrayOf(1, 2))
    mapped.write(shortArrayOf(3, 4), offset = 2u)
    mapped.write(intArrayOf(5), offset = 8u)
    mapped.write(floatArrayOf(6.5f), offset = 12u)
    mapped.write(longArrayOf(7, Long.MIN_VALUE), offset = 16u)

    assertContentEquals(byteArrayOf(1, 2), ByteArray(2).also { mapped.read(it) })
    assertContentEquals(shortArrayOf(3, 4), ShortArray(2).also { mapped.read(it, offset = 2u) })
    assertContentEquals(intArrayOf(5), IntArray(1).also { mapped.read(it, offset = 8u) })
    assertContentEquals(floatArrayOf(6.5f), FloatArray(1).also { mapped.read(it, offset = 12u) })
    assertContentEquals(longArrayOf(7, Long.MIN_VALUE), LongArray(2).also { mapped.read(it, offset = 16u) })
  }

  @Test
  fun `only the elements between the indices are copied`() = withMappedMemory(16) { mapped ->
    mapped.write(intArrayOf(1, 2, 3, 4), offset = 4u, startIndex = 1, endIndex = 3)

    assertContentEquals(intArrayOf(0, 2, 3, 0), IntArray(4).also { mapped.read(it) })

    val destination = intArrayOf(9, 9, 9, 9)
    mapped.read(destination, offset = 4u, startIndex = 2)
    assertContentEquals(intArrayOf(9, 9, 2, 3), destination)
  }

  @Test
  fun `elements beyond the mapped range are rejected and nothing is copied`() = withMappedMemory(8) { mapped ->
    val failure = assertFailsWith<IllegalArgumentException> { mapped.write(intArrayOf(1, 2), offset = 4u) }
    assertEquals("The 8 bytes at the offset 4 are not in the mapped range of 8 bytes", failure.message)

    assertFailsWith<IllegalArgumentException> { mapped.write(byteArrayOf(1), offset = 8u) }
    assertFailsWith<IllegalArgumentException> { mapped.read(ByteArray(9)) }
    assertContentEquals(ByteArray(8), ByteArray(8).also { mapped.read(it) })
  }

  @Test
  fun `an offset that would overflow is rejected`() = withMappedMemory(8) { mapped ->
    assertFailsWith<IllegalArgumentException> { mapped.write(intArrayOf(1), offset = ULong.MAX_VALUE - 3u) }
    assertFailsWith<IllegalArgumentException> { mapped.read(IntArray(1), offset = ULong.MAX_VALUE - 3u) }
  }

  @Test
  fun `indices outside of the array are rejected`() = withMappedMemory(16) { mapped ->
    val array = IntArray(2)

    assertFailsWith<IllegalArgumentException> { mapped.write(array, startIndex = -1) }
    assertFailsWith<IllegalArgumentException> { mapped.write(array, startIndex = 2, endIndex = 1) }
    val failure = assertFailsWith<IllegalArgumentException> { mapped.read(array, endIndex = 3) }
    assertEquals("The elements from 0 to before 3 are not in the array of 2 elements", failure.message)
  }

  @Test
  fun `an empty array fits at the end of the range`() = withMappedMemory(8) { mapped ->
    mapped.write(IntArray(0), offset = 8u)
    mapped.read(IntArray(2), offset = 8u, startIndex = 2)
  }

  /** Runs the [test] with zeroed memory of [size] bytes. */
  private fun withMappedMemory(size: Int, test: (VulkanMappedMemory) -> Unit) = memScoped {
    test(VulkanMappedMemory(allocArray<ByteVar>(size), size.toULong()))
  }
}
