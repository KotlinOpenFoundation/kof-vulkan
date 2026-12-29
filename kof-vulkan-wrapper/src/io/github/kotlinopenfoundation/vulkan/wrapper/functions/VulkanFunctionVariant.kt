package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi

/**
 * A way to get a Vulkan function: by its own name, or by that of an alias from an extension.
 *
 * @param requirements The Vulkan versions and extensions that are needed together,
 * e.g. `VK_VERSION_1_3` or `VK_KHR_synchronization2`.
 */
@VulkanModuleApi
class VulkanFunctionVariant(val name: String, vararg val requirements: String)
