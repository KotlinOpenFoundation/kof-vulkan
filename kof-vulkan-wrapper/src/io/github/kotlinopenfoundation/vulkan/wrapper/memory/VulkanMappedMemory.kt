@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.plus
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.posix.memcpy

/**
 * A range of device memory that the application can access, as returned by `vkMapMemory`.
 *
 * The functions copy the elements of an array from `startIndex` to before `endIndex`,
 * and fail if they do not fit into the mapped range at the `offset`, which is in bytes from its start.
 * Numbers have the byte order of the machine, as Vulkan expects.
 *
 * Without `VulkanMemoryPropertyFlags.HostCoherent` the device only sees what was written after
 * `vkFlushMappedMemoryRanges`, and reading needs `vkInvalidateMappedMemoryRanges` before.
 * The device must not access the same memory at the same time.
 *
 * @param nativePointer The address of the range, which is only valid until the memory is unmapped or freed.
 * @param size The size of the range in bytes.
 */
class VulkanMappedMemory @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: COpaquePointer,
  val size: ULong,
) {

  /** Writes the elements of the [source] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun write(source: ByteArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = source.size) {
    copy(ArrayRange(source.size, startIndex, endIndex, Byte.SIZE_BYTES), offset) { mapped, byteCount ->
      source.usePinned { memcpy(mapped, it.addressOf(startIndex), byteCount.convert()) }
    }
  }

  /** Writes the elements of the [source] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun write(source: ShortArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = source.size) {
    copy(ArrayRange(source.size, startIndex, endIndex, Short.SIZE_BYTES), offset) { mapped, byteCount ->
      source.usePinned { memcpy(mapped, it.addressOf(startIndex), byteCount.convert()) }
    }
  }

  /** Writes the elements of the [source] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun write(source: IntArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = source.size) {
    copy(ArrayRange(source.size, startIndex, endIndex, Int.SIZE_BYTES), offset) { mapped, byteCount ->
      source.usePinned { memcpy(mapped, it.addressOf(startIndex), byteCount.convert()) }
    }
  }

  /** Writes the elements of the [source] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun write(source: LongArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = source.size) {
    copy(ArrayRange(source.size, startIndex, endIndex, Long.SIZE_BYTES), offset) { mapped, byteCount ->
      source.usePinned { memcpy(mapped, it.addressOf(startIndex), byteCount.convert()) }
    }
  }

  /** Writes the elements of the [source] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun write(source: FloatArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = source.size) {
    copy(ArrayRange(source.size, startIndex, endIndex, Float.SIZE_BYTES), offset) { mapped, byteCount ->
      source.usePinned { memcpy(mapped, it.addressOf(startIndex), byteCount.convert()) }
    }
  }

  /** Reads the elements of the [destination] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun read(destination: ByteArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = destination.size) {
    copy(ArrayRange(destination.size, startIndex, endIndex, Byte.SIZE_BYTES), offset) { mapped, byteCount ->
      destination.usePinned { memcpy(it.addressOf(startIndex), mapped, byteCount.convert()) }
    }
  }

  /** Reads the elements of the [destination] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun read(destination: ShortArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = destination.size) {
    copy(ArrayRange(destination.size, startIndex, endIndex, Short.SIZE_BYTES), offset) { mapped, byteCount ->
      destination.usePinned { memcpy(it.addressOf(startIndex), mapped, byteCount.convert()) }
    }
  }

  /** Reads the elements of the [destination] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun read(destination: IntArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = destination.size) {
    copy(ArrayRange(destination.size, startIndex, endIndex, Int.SIZE_BYTES), offset) { mapped, byteCount ->
      destination.usePinned { memcpy(it.addressOf(startIndex), mapped, byteCount.convert()) }
    }
  }

  /** Reads the elements of the [destination] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun read(destination: LongArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = destination.size) {
    copy(ArrayRange(destination.size, startIndex, endIndex, Long.SIZE_BYTES), offset) { mapped, byteCount ->
      destination.usePinned { memcpy(it.addressOf(startIndex), mapped, byteCount.convert()) }
    }
  }

  /** Reads the elements of the [destination] from [startIndex] to before [endIndex] at the [offset] in bytes. */
  fun read(destination: FloatArray, offset: ULong = 0u, startIndex: Int = 0, endIndex: Int = destination.size) {
    copy(ArrayRange(destination.size, startIndex, endIndex, Float.SIZE_BYTES), offset) { mapped, byteCount ->
      destination.usePinned { memcpy(it.addressOf(startIndex), mapped, byteCount.convert()) }
    }
  }

  /** Calls [copyBytes] with the address at the [offset] unless the [range] is empty. */
  private inline fun copy(range: ArrayRange, offset: ULong, copyBytes: (CPointer<ByteVar>?, byteCount: ULong) -> Unit) {
    val byteCount = range.byteCount
    // the sum of offset and count could overflow
    require(offset <= size && byteCount <= size - offset) {
      "The $byteCount bytes at the offset $offset are not in the mapped range of $size bytes"
    }
    if (byteCount > 0u) copyBytes(nativePointer.reinterpret<ByteVar>() + offset.toLong(), byteCount)
  }
}

private class ArrayRange(arraySize: Int, startIndex: Int, endIndex: Int, elementSize: Int) {

  init {
    require(startIndex in 0..endIndex && endIndex <= arraySize) {
      "The elements from $startIndex to before $endIndex are not in the array of $arraySize elements"
    }
  }

  val byteCount: ULong = (endIndex - startIndex).toULong() * elementSize.toULong()
}
