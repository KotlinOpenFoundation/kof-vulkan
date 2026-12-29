@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueryResultFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanQueryPoolHandle
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.invoke
import kotlinx.cinterop.usePinned
import platform.posix.memcpy

/**
 * What `vkGetQueryPoolResults` returned.
 *
 * @param result [VulkanResult.Success], or [VulkanResult.NotReady] if some of the queries have no results yet.
 * Only with the flag `VulkanQueryResultFlags.WithAvailability` the [data] tells which ones,
 * as the bytes of the others are zero.
 * @param data The numbers of each query, which start at multiples of the stride.
 */
class VulkanQueryPoolResults(val result: VulkanResult, val data: ByteArray) {

  /** Returns the [data] as numbers of 32 bits, which it has without the flag `VulkanQueryResultFlags.Result64`. */
  fun toUIntArray(): UIntArray = UIntArray(numberCount(UInt.SIZE_BYTES)).also { numbers ->
    if (data.isNotEmpty()) numbers.usePinned { copyData(it.addressOf(0)) }
  }

  /** Returns the [data] as numbers of 64 bits, which it has with the flag `VulkanQueryResultFlags.Result64`. */
  fun toULongArray(): ULongArray = ULongArray(numberCount(ULong.SIZE_BYTES)).also { numbers ->
    if (data.isNotEmpty()) numbers.usePinned { copyData(it.addressOf(0)) }
  }

  private fun numberCount(numberSize: Int): Int {
    check(data.size % numberSize == 0) { "The ${data.size} bytes are not a multiple of numbers with $numberSize bytes" }
    return data.size / numberSize
  }

  private fun copyData(target: COpaquePointer) {
    data.usePinned { memcpy(target, it.addressOf(0), data.size.convert()) }
  }
}

/**
 * The Vulkan function `vkGetQueryPoolResults`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkGetQueryPoolResults.html).
 *
 * With the flag `VulkanQueryResultFlags.Wait` it blocks the thread, and canceling a coroutine does not interrupt it.
 *
 * @param dataSize The size of the results of all queries in bytes.
 * @param stride The distance between the results of two queries in bytes.
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.ErrorDeviceLost]
 * @since Vulkan 1.0
 */
fun vkGetQueryPoolResults(
  device: VulkanDeviceHandle,
  queryPool: VulkanQueryPoolHandle,
  firstQuery: UInt,
  queryCount: UInt,
  dataSize: ULong,
  stride: ULong,
  flags: VulkanQueryResultFlags = VulkanQueryResultFlags.None,
): VulkanQueryPoolResults {
  require(dataSize > 0u) { "vkGetQueryPoolResults needs a size for the results of $queryCount queries" }

  val data = ByteArray(arraySize("vkGetQueryPoolResults", dataSize))
  val result = data.usePinned {
    vkGetQueryPoolResults(device, queryPool, firstQuery, queryCount, dataSize, it.addressOf(0), stride, flags)
  }
  return VulkanQueryPoolResults(result, data)
}

/**
 * The Vulkan function `vkGetQueryPoolResults`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkGetQueryPoolResults.html).
 *
 * With the flag `VulkanQueryResultFlags.Wait` it blocks the thread, and canceling a coroutine does not interrupt it.
 *
 * @param dataSize The size of the memory at [data] in bytes, which is not checked.
 * @param stride The distance between the results of two queries in bytes.
 * @return [VulkanResult.Success], or [VulkanResult.NotReady] if some of the queries have no results yet
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.ErrorDeviceLost]
 * @since Vulkan 1.0
 */
@VulkanNativeInterop
fun vkGetQueryPoolResults(
  device: VulkanDeviceHandle,
  queryPool: VulkanQueryPoolHandle,
  firstQuery: UInt,
  queryCount: UInt,
  dataSize: ULong,
  data: COpaquePointer,
  stride: ULong,
  flags: VulkanQueryResultFlags = VulkanQueryResultFlags.None,
): VulkanResult {
  val functions = device.functions
  val function = functions.vkGetQueryPoolResults ?: functions.source.notAvailable("vkGetQueryPoolResults")
  val result = function(
    device.nativePointer,
    queryPool.nativePointer,
    firstQuery,
    queryCount,
    dataSize,
    data,
    stride,
    flags.vulkanValue,
  )
  checkResult("vkGetQueryPoolResults", result)
  return VulkanResult(result)
}
