package io.github.kotlinopenfoundation.vulkan.wrapper.loader

/** Thrown if the system has no Vulkan loader, e.g. as no driver for Vulkan is installed. */
class VulkanLoaderNotFoundException internal constructor(message: String) : RuntimeException(message)
