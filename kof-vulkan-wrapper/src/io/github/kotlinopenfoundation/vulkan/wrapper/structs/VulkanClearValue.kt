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

  /** @param color The value for a color attachment. */
  data class Color(val color: VulkanClearColorValue) : VulkanClearValue

  /** @param depthStencil The value for an attachment with depth, stencil or both. */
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

  /**
   * For all formats that are not integers, also normalized ones.
   *
   * @param red The first component.
   * @param green The second component.
   * @param blue The third component.
   * @param alpha The fourth component.
   */
  data class Float32(val red: Float, val green: Float, val blue: Float, val alpha: Float) : VulkanClearColorValue

  /**
   * For formats with signed integers.
   *
   * @param red The first component.
   * @param green The second component.
   * @param blue The third component.
   * @param alpha The fourth component.
   */
  data class Int32(val red: Int, val green: Int, val blue: Int, val alpha: Int) : VulkanClearColorValue

  /**
   * For formats with unsigned integers.
   *
   * @param red The first component.
   * @param green The second component.
   * @param blue The third component.
   * @param alpha The fourth component.
   */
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
  // not with a list, as it is called while commands are recorded
  when (this) {
    is VulkanClearColorValue.Float32 -> {
      native.float32[0] = red
      native.float32[1] = green
      native.float32[2] = blue
      native.float32[3] = alpha
    }

    is VulkanClearColorValue.Int32 -> {
      native.int32[0] = red
      native.int32[1] = green
      native.int32[2] = blue
      native.int32[3] = alpha
    }

    is VulkanClearColorValue.UInt32 -> {
      native.uint32[0] = red
      native.uint32[1] = green
      native.uint32[2] = blue
      native.uint32[3] = alpha
    }
  }
}
