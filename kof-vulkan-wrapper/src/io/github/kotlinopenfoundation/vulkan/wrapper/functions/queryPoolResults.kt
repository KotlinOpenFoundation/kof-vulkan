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

/** The bytes of a query of the core: a number of 64 bits for each of 32 possible flags, and the availability. */
private const val MAX_QUERY_SIZE = (32 + 1) * ULong.SIZE_BYTES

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
 * @param dataSize The size of the results of all queries in bytes; a query can have more than one number.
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
  require(haveSpaceForNumbers(dataSize, queryCount, stride, flags)) {
    "The $dataSize bytes for vkGetQueryPoolResults are too few for $queryCount queries with a distance of $stride bytes"
  }
  require(dataSize <= (Int.MAX_VALUE - MAX_QUERY_SIZE).toULong()) {
    "The $dataSize bytes for vkGetQueryPoolResults do not fit into an array"
  }

  // drivers can write all numbers of the last query, also if the size is too small for them
  val data = ByteArray(dataSize.toInt() + MAX_QUERY_SIZE)
  val result = data.usePinned {
    vkGetQueryPoolResults(device, queryPool, firstQuery, queryCount, dataSize, it.addressOf(0), stride, flags)
  }
  return VulkanQueryPoolResults(result, data.copyOf(dataSize.toInt()))
}

/** Whether at least one number of each query fits, so that no query starts behind the results. */
private fun haveSpaceForNumbers(
  dataSize: ULong,
  queryCount: UInt,
  stride: ULong,
  flags: VulkanQueryResultFlags,
): Boolean {
  val numberSize = if (VulkanQueryResultFlags.Result64 in flags) ULong.SIZE_BYTES else UInt.SIZE_BYTES
  val numberCount = if (VulkanQueryResultFlags.WithAvailability in flags) 2 else 1
  val lastSize = (numberSize * numberCount).toULong()
  if (dataSize < lastSize) return false

  // a division, as a product could overflow
  return queryCount <= 1u || stride <= (dataSize - lastSize) / (queryCount - 1u)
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
