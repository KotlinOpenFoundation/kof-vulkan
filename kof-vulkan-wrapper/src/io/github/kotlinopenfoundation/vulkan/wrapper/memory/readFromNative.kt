@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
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

@VulkanModuleApi
fun CPointer<UByteVar>.readUuid(): Uuid = Uuid.fromByteArray(reinterpret<ByteVar>().readBytes(Uuid.SIZE_BYTES))
