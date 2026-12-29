@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VkClearColorValue
import io.github.kotlinopenfoundation.vulkan.cinterop.VkClearValue
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.set

/** The Vulkan union [VkClearValue](https://registry.khronos.org/vulkan/specs/latest/man/html/VkClearValue.html). */
sealed interface VulkanClearValue {

  data class Color(val color: VulkanClearColorValue) : VulkanClearValue

  data class DepthStencil(val depthStencil: VulkanClearDepthStencilValue) : VulkanClearValue
}

/**
 * The Vulkan union
 * [VkClearColorValue](https://registry.khronos.org/vulkan/specs/latest/man/html/VkClearColorValue.html).
 *
 * The variant has to match the format of the image: [Int32] and [UInt32] for signed and unsigned integer formats,
 * and [Float32] for all others.
 */
sealed interface VulkanClearColorValue {

  data class Float32(val red: Float, val green: Float, val blue: Float, val alpha: Float) : VulkanClearColorValue

  data class Int32(val red: Int, val green: Int, val blue: Int, val alpha: Int) : VulkanClearColorValue

  data class UInt32(val red: UInt, val green: UInt, val blue: UInt, val alpha: UInt) : VulkanClearColorValue
}

@VulkanModuleApi
fun VulkanClearValue.writeTo(native: VkClearValue, scratch: ScratchBuffer) {
  when (this) {
    is VulkanClearValue.Color -> color.writeTo(native.color, scratch)
    is VulkanClearValue.DepthStencil -> depthStencil.writeTo(native.depthStencil, scratch)
  }
}

/** [scratch] is not used, but generated code passes it to the functions of all types. */
@VulkanModuleApi
fun VulkanClearColorValue.writeTo(native: VkClearColorValue, @Suppress("unused") scratch: ScratchBuffer) {
  when (this) {
    is VulkanClearColorValue.Float32 ->
      listOf(red, green, blue, alpha).forEachIndexed { index, value -> native.float32[index] = value }

    is VulkanClearColorValue.Int32 ->
      listOf(red, green, blue, alpha).forEachIndexed { index, value -> native.int32[index] = value }

    is VulkanClearColorValue.UInt32 ->
      listOf(red, green, blue, alpha).forEachIndexed { index, value -> native.uint32[index] = value }
  }
}
