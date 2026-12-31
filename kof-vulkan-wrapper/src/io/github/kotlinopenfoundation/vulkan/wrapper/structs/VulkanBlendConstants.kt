package io.github.kotlinopenfoundation.vulkan.wrapper.structs

/**
 * The color for blend factors such as `VulkanBlendFactor.ConstantColor`; an array of four numbers in Vulkan.
 *
 * @param red The first number.
 * @param green The second number.
 * @param blue The third number.
 * @param alpha The fourth number.
 */
data class VulkanBlendConstants(val red: Float, val green: Float, val blue: Float, val alpha: Float)
