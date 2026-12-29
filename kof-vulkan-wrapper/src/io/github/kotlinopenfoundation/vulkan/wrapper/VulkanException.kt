package io.github.kotlinopenfoundation.vulkan.wrapper

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult

/**
 * Thrown if a Vulkan function returns an error.
 *
 * @param functionName The name of the function, e.g. `vkCreateDevice`.
 */
class VulkanException(val functionName: String, val result: VulkanResult) :
  RuntimeException("$functionName failed with $result")
