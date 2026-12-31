package io.github.kotlinopenfoundation.vulkan.wrapper.structs

/**
 * The number of compute work groups, or of invocations in one, by dimension; an array of three numbers in Vulkan.
 *
 * @param x The first dimension.
 * @param y The second dimension.
 * @param z The third dimension.
 */
data class VulkanWorkGroupDimensions(val x: UInt, val y: UInt, val z: UInt)
