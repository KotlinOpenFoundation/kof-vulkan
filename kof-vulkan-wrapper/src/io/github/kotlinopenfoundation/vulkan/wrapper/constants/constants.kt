@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.constants

import kotlinx.cinterop.ExperimentalForeignApi

// The qualified names refer to the constants of the bindings, which have the same names

/** A size that includes everything from the offset to the end of a buffer or of device memory. */
const val VK_WHOLE_SIZE: ULong = io.github.kotlinopenfoundation.vulkan.cinterop.VK_WHOLE_SIZE

/** A number of mip levels that includes all from the first one to the last one of an image. */
const val VK_REMAINING_MIP_LEVELS: UInt = io.github.kotlinopenfoundation.vulkan.cinterop.VK_REMAINING_MIP_LEVELS

/** A number of array layers that includes all from the first one to the last one of an image. */
const val VK_REMAINING_ARRAY_LAYERS: UInt = io.github.kotlinopenfoundation.vulkan.cinterop.VK_REMAINING_ARRAY_LAYERS

/** A maximum level of detail of a sampler that does not limit it. */
const val VK_LOD_CLAMP_NONE: Float = io.github.kotlinopenfoundation.vulkan.cinterop.VK_LOD_CLAMP_NONE

/**
 * The extension that lists drivers which support only a part of Vulkan, e.g. MoltenVK on macOS.
 * Instances with this extension also need the flag `VulkanInstanceCreateFlags.EnumeratePortability`.
 */
const val VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME: String =
  io.github.kotlinopenfoundation.vulkan.cinterop.VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME
