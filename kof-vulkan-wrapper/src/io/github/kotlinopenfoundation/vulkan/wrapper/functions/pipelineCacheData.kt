@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineCacheHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.posix.size_tVar

/**
 * The Vulkan function `vkGetPipelineCacheData`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkGetPipelineCacheData.html).
 *
 * Returns all data, for `VulkanPipelineCacheCreateInfo.initialData` when the application runs again.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory] or [VulkanResult.ErrorOutOfDeviceMemory]
 * @since Vulkan 1.0
 */
fun vkGetPipelineCacheData(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle,
): ByteArray {
  val functions = device.functions
  val function = functions.vkGetPipelineCacheData ?: functions.source.notAvailable("vkGetPipelineCacheData")

  while (true) {
    val data = withScratchBuffer { scratch ->
      val dataSize = scratch.alloc<size_tVar>()
      checkResult(
        "vkGetPipelineCacheData",
        function(device.nativePointer, pipelineCache.nativePointer, dataSize.ptr, null),
      )
      if (dataSize.value == 0uL) return@withScratchBuffer ByteArray(0)

      // the data can have several megabytes, so Vulkan writes it directly into the array
      val array = ByteArray(arraySize("vkGetPipelineCacheData", dataSize.value))
      val result = array.usePinned {
        function(device.nativePointer, pipelineCache.nativePointer, dataSize.ptr, it.addressOf(0))
      }
      checkResult("vkGetPipelineCacheData", result)
      // the cache grew between the calls if the data is incomplete
      if (result == VK_INCOMPLETE) null else array.copyOf(dataSize.value.toInt())
    }
    if (data != null) return data
  }
}

/** Returns the size of an array for [dataSize] bytes. */
internal fun arraySize(functionName: String, dataSize: ULong): Int {
  require(dataSize <= Int.MAX_VALUE.toULong()) { "The $dataSize bytes of $functionName do not fit into an array" }
  return dataSize.toInt()
}
