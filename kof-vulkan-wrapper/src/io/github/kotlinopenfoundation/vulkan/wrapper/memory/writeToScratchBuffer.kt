@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CVariable
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import platform.posix.memcpy

/**
 * Copies the first [size] elements of [list] to a C array with the function [write].
 * Returns `null` for no elements, as Vulkan does with optional arrays.
 */
@VulkanModuleApi
inline fun <T, reified N : CVariable> ScratchBuffer.writeList(
  list: List<T>,
  size: Int,
  write: (value: T, variable: N) -> Unit,
): CPointer<N>? {
  if (size == 0) return null

  val array = allocArray<N>(size)
  for (index in 0 until size) {
    write(list[index], array[index])
  }
  return array
}

/** Copies [bytes] to a C array, or returns `null` for no bytes. */
@VulkanModuleApi
fun ScratchBuffer.writeBytes(bytes: ByteArray): CPointer<ByteVar>? {
  if (bytes.isEmpty()) return null

  val array = allocArray<ByteVar>(bytes.size)
  bytes.usePinned { memcpy(array, it.addressOf(0), bytes.size.convert()) }
  return array
}

/** Copies [numbers] to a C array, or returns `null` for no numbers. */
@VulkanModuleApi
fun ScratchBuffer.writeNumbers(numbers: UIntArray): CPointer<UIntVar>? {
  if (numbers.isEmpty()) return null

  val array = allocArray<UIntVar>(numbers.size)
  val byteCount = numbers.size.toLong() * UInt.SIZE_BYTES
  numbers.usePinned { memcpy(array, it.addressOf(0), byteCount.convert()) }
  return array
}

/** Returns a C array of [size] elements that Vulkan can fill, or `null` for no elements. */
@VulkanModuleApi
inline fun <reified N : CVariable> ScratchBuffer.allocateList(size: UInt): CPointer<N>? =
  if (size == 0u) null else allocArray<N>(size.toInt())

/**
 * Copies [text] to a C string.
 * A zero character is rejected, as Vulkan would not read what follows it.
 */
@VulkanModuleApi
fun ScratchBuffer.writeString(text: String): CPointer<ByteVar> {
  require('\u0000' !in text) { "The text '$text' contains a zero character at index ${text.indexOf('\u0000')}" }

  val bytes = text.encodeToByteArray()
  // the memory is zeroed, so the text is terminated
  val array = allocArray<ByteVar>(bytes.size + 1)
  if (bytes.isNotEmpty()) {
    bytes.usePinned { memcpy(array, it.addressOf(0), bytes.size.convert()) }
  }
  return array
}

/** Returns a C struct or number that is filled by [write]. */
@VulkanModuleApi
inline fun <reified N : CVariable> ScratchBuffer.writeVariable(write: (N) -> Unit): CPointer<N> {
  val variable = alloc<N>()
  write(variable)
  return variable.ptr
}
