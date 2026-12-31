package io.github.kotlinopenfoundation.vulkan.wrapper

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult

/**
 * Thrown if a Vulkan function returns an error.
 *
 * @param functionName The name of the function, e.g. `vkCreateDevice`.
 * @param result The error, which can also be one that this version of the wrapper does not know.
 */
class VulkanException(val functionName: String, val result: VulkanResult) :
  RuntimeException("$functionName failed with $result")
