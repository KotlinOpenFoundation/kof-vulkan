@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkMemoryMapInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkResult
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_WHOLE_SIZE
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanMemoryMapFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.VulkanMappedMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryMapInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkMapMemory`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkMapMemory.html).
 *
 * The [size] must not be [VK_WHOLE_SIZE], as the returned object checks the bounds of the mapped range.
 * After [vkUnmapMemory] or [vkFreeMemory] the object must not be used anymore, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `memory`
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.ErrorMemoryMapFailed]
 * @since Vulkan 1.0
 */
fun vkMapMemory(
  device: VulkanDeviceHandle,
  memory: VulkanDeviceMemoryHandle,
  offset: ULong,
  size: ULong,
  flags: VulkanMemoryMapFlags = VulkanMemoryMapFlags.None,
): VulkanMappedMemory {
  val functions = device.functions
  val function = functions.vkMapMemory ?: functions.source.notAvailable("vkMapMemory")
  return mappedMemory("vkMapMemory", size) { _, data ->
    function(device.nativePointer, memory.nativePointer, offset, size, flags.vulkanValue, data)
  }
}

/**
 * The Vulkan function `vkMapMemory2`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkMapMemory2.html).
 *
 * The size must not be [VK_WHOLE_SIZE], as the returned object checks the bounds of the mapped range.
 * After [vkUnmapMemory2] or [vkFreeMemory] the object must not be used anymore, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `memoryMapInfo.memory`
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.ErrorMemoryMapFailed]
 * @since Vulkan 1.4
 */
fun vkMapMemory2(
  device: VulkanDeviceHandle,
  memoryMapInfo: VulkanMemoryMapInfo,
): VulkanMappedMemory {
  val functions = device.functions
  val function = functions.vkMapMemory2 ?: functions.source.notAvailable("vkMapMemory2")
  return mappedMemory("vkMapMemory2", memoryMapInfo.size) { scratch, data ->
    val nativeMemoryMapInfo = scratch.writeVariable<VkMemoryMapInfo> { memoryMapInfo.writeTo(it, scratch) }
    function(device.nativePointer, nativeMemoryMapInfo, data)
  }
}

/** Calls [map] with a pointer to the variable for the address of the mapped range. */
private inline fun mappedMemory(
  functionName: String,
  size: ULong,
  crossinline map: (scratch: ScratchBuffer, data: CPointer<COpaquePointerVar>) -> VkResult,
): VulkanMappedMemory {
  require(size != VK_WHOLE_SIZE) { "$functionName needs the size of the range instead of VK_WHOLE_SIZE" }

  return withScratchBuffer { scratch ->
    val data = scratch.alloc<COpaquePointerVar>()
    checkResult(functionName, map(scratch, data.ptr))
    VulkanMappedMemory(checkNotNull(data.value) { "$functionName returned no address" }, size)
  }
}
