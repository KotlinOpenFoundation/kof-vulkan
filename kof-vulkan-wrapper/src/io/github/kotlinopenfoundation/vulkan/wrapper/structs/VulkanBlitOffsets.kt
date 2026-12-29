package io.github.kotlinopenfoundation.vulkan.wrapper.structs

/**
 * The bounds of a region to blit; an array of two offsets in Vulkan.
 *
 * The region is mirrored if [end] is before [start] in one dimension.
 */
data class VulkanBlitOffsets(val start: VulkanOffset3D, val end: VulkanOffset3D)
