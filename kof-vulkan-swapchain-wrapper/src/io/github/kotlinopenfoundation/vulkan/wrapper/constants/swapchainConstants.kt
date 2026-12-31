@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.constants

import kotlinx.cinterop.ExperimentalForeignApi

// The qualified names refer to the constants of the bindings, which have the same names

/** The extension of an instance for surfaces, which also needs the extension for those of the platform. */
const val VK_KHR_SURFACE_EXTENSION_NAME: String =
  io.github.kotlinopenfoundation.vulkan.cinterop.VK_KHR_SURFACE_EXTENSION_NAME

/** The extension of a device for swapchains. */
const val VK_KHR_SWAPCHAIN_EXTENSION_NAME: String =
  io.github.kotlinopenfoundation.vulkan.cinterop.VK_KHR_SWAPCHAIN_EXTENSION_NAME
