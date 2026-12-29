@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanObject
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPrivateDataSlotHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ULongVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkSetPrivateData`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkSetPrivateData.html).
 *
 * @param vulkanObject The device or one of its objects, which the [data] is stored for.
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory]
 * @since Vulkan 1.3
 */
fun vkSetPrivateData(
  device: VulkanDeviceHandle,
  vulkanObject: VulkanObject,
  privateDataSlot: VulkanPrivateDataSlotHandle,
  data: ULong,
) {
  val functions = device.functions
  val function = functions.vkSetPrivateData ?: functions.source.notAvailable("vkSetPrivateData")
  val result = function(
    device.nativePointer,
    vulkanObject.objectType.vulkanValue,
    vulkanObject.objectHandle,
    privateDataSlot.nativePointer,
    data,
  )
  checkResult("vkSetPrivateData", result)
}

/**
 * The Vulkan function `vkGetPrivateData`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkGetPrivateData.html).
 *
 * Returns zero if no data was stored for the [vulkanObject].
 *
 * @since Vulkan 1.3
 */
fun vkGetPrivateData(
  device: VulkanDeviceHandle,
  vulkanObject: VulkanObject,
  privateDataSlot: VulkanPrivateDataSlotHandle,
): ULong {
  val functions = device.functions
  val function = functions.vkGetPrivateData ?: functions.source.notAvailable("vkGetPrivateData")
  return withScratchBuffer { scratch ->
    val nativeData = scratch.alloc<ULongVar>()
    function(
      device.nativePointer,
      vulkanObject.objectType.vulkanValue,
      vulkanObject.objectHandle,
      privateDataSlot.nativePointer,
      nativeData.ptr,
    )
    nativeData.value
  }
}
