@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CVariable
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlin.uuid.Uuid

/** Returns the eight bytes of a Windows `LUID` as a number. */
@VulkanModuleApi
fun CPointer<UByteVar>.readLuid(): ULong = readBytes(ULong.SIZE_BYTES).foldRight(0uL) { byte, value ->
  (value shl Byte.SIZE_BITS) or byte.toUByte().toULong()
}

/** Returns the text up to the terminating zero, or of all [size] bytes if there is none. */
@VulkanModuleApi
fun CPointer<ByteVar>.readString(size: Int): String = readBytes(size).toKString()

/** Returns the [size] elements of an array that Vulkan filled, which has to exist unless it is empty. */
@VulkanModuleApi
inline fun <N : CVariable, T> CPointer<N>?.readList(size: UInt, read: (array: CPointer<N>, index: Int) -> T): List<T> {
  if (size == 0u) return emptyList()

  val array = checkNotNull(this) { "There is no memory for the $size elements that Vulkan can return" }
  return List(size.toInt()) { read(array, it) }
}

@VulkanModuleApi
fun CPointer<UByteVar>.readUuid(): Uuid = Uuid.fromByteArray(reinterpret<ByteVar>().readBytes(Uuid.SIZE_BYTES))
