package io.github.kotlinopenfoundation.vulkan.generator

/** What introduced a type, a constant or a function. */
internal sealed interface VulkanOrigin

/** @param version The first version of the core with it, e.g. `1.3`. */
internal data class CoreVersion(val version: String) : VulkanOrigin

/** @param name The extension that has to be enabled, e.g. `VK_KHR_swapchain`. */
internal data class VulkanExtension(val name: String) : VulkanOrigin

/** The tag for the KDoc of the declaration. */
internal val VulkanOrigin.sinceTag: String
  get() = when (this) {
    is CoreVersion -> "@since Vulkan $version"
    is VulkanExtension -> "@since `$name`"
  }
