@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineLayoutHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeBytes
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke

/**
 * The Vulkan function `vkCmdPushConstants`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCmdPushConstants.html).
 *
 * Other threads must not use at the same time:
 * - `commandBuffer`
 *
 * @since Vulkan 1.0
 */
fun vkCmdPushConstants(
  commandBuffer: VulkanCommandBufferHandle,
  layout: VulkanPipelineLayoutHandle,
  stageFlags: VulkanShaderStageFlags,
  offset: UInt,
  values: ByteArray,
) {
  withScratchBuffer { scratch ->
    val nativeValues = scratch.writeBytes(values)
    pushConstants(commandBuffer, layout, stageFlags, offset, values.size.toUInt(), nativeValues)
  }
}

/**
 * The Vulkan function `vkCmdPushConstants`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCmdPushConstants.html).
 *
 * The memory at [values] has to be valid until the call returns, and large enough, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `commandBuffer`
 *
 * @since Vulkan 1.0
 */
@VulkanNativeInterop
fun vkCmdPushConstants(
  commandBuffer: VulkanCommandBufferHandle,
  layout: VulkanPipelineLayoutHandle,
  stageFlags: VulkanShaderStageFlags,
  offset: UInt,
  size: UInt,
  values: COpaquePointer,
) {
  pushConstants(commandBuffer, layout, stageFlags, offset, size, values)
}

private fun pushConstants(
  commandBuffer: VulkanCommandBufferHandle,
  layout: VulkanPipelineLayoutHandle,
  stageFlags: VulkanShaderStageFlags,
  offset: UInt,
  size: UInt,
  values: COpaquePointer?,
) {
  val functions = commandBuffer.device.functions
  val function = functions.vkCmdPushConstants ?: functions.source.notAvailable("vkCmdPushConstants")
  function(commandBuffer.nativePointer, layout.nativePointer, stageFlags.vulkanValue, offset, size, values)
}

/**
 * The Vulkan function `vkCmdUpdateBuffer`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCmdUpdateBuffer.html).
 *
 * Other threads must not use at the same time:
 * - `commandBuffer`
 *
 * @since Vulkan 1.0
 */
fun vkCmdUpdateBuffer(
  commandBuffer: VulkanCommandBufferHandle,
  dstBuffer: VulkanBufferHandle,
  dstOffset: ULong,
  data: ByteArray,
) {
  withScratchBuffer { scratch ->
    val nativeData = scratch.writeBytes(data)
    updateBuffer(commandBuffer, dstBuffer, dstOffset, data.size.toULong(), nativeData)
  }
}

/**
 * The Vulkan function `vkCmdUpdateBuffer`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCmdUpdateBuffer.html).
 *
 * The memory at [data] has to be valid until the call returns, and large enough, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `commandBuffer`
 *
 * @since Vulkan 1.0
 */
@VulkanNativeInterop
fun vkCmdUpdateBuffer(
  commandBuffer: VulkanCommandBufferHandle,
  dstBuffer: VulkanBufferHandle,
  dstOffset: ULong,
  dataSize: ULong,
  data: COpaquePointer,
) {
  updateBuffer(commandBuffer, dstBuffer, dstOffset, dataSize, data)
}

private fun updateBuffer(
  commandBuffer: VulkanCommandBufferHandle,
  dstBuffer: VulkanBufferHandle,
  dstOffset: ULong,
  dataSize: ULong,
  data: COpaquePointer?,
) {
  val functions = commandBuffer.device.functions
  val function = functions.vkCmdUpdateBuffer ?: functions.source.notAvailable("vkCmdUpdateBuffer")
  function(commandBuffer.nativePointer, dstBuffer.nativePointer, dstOffset, dataSize, data)
}
