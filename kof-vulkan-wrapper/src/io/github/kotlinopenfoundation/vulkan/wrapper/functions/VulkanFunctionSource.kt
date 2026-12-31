@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkVoidFunction
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ExperimentalForeignApi

/**
 * Finds the functions for a handle.
 *
 * Drivers can return addresses of functions that must not be called, e.g. of a later Vulkan version than requested.
 * Therefore the versions and extensions decide which function is loaded, and not its address.
 *
 * @param owner What the functions are loaded for, e.g. `VkDevice`, for error messages.
 * @param variantsByFunction The variants of each function, in the order in which they are tried.
 * @param isAvailable Whether a Vulkan version or an extension, e.g. `VK_VERSION_1_3`, can be used.
 * @param addressOf Returns the address of the function with this name, or `null` if the driver does not have it.
 */
@VulkanModuleApi
class VulkanFunctionSource(
  private val owner: String,
  private val variantsByFunction: Map<String, List<VulkanFunctionVariant>>,
  private val isAvailable: (String) -> Boolean,
  private val addressOf: (VulkanFunctionVariant) -> PFN_vkVoidFunction?,
) {

  /** Returns `null` if the function is not available. */
  fun find(functionName: String): PFN_vkVoidFunction? =
    availableVariants(functionName).firstNotNullOfOrNull(addressOf)

  /** Reports the call of a function for which [find] returned `null`. */
  fun notAvailable(functionName: String): Nothing {
    val reason = if (availableVariants(functionName).any()) {
      "the Vulkan driver does not have it, although the enabled version or extensions contain it"
    } else {
      "enable " + variantsOf(functionName).joinToString(" or ") { variant ->
        variant.requirements.joinToString(" with ", transform = ::readableName)
      }
    }
    error("$functionName is not available for this $owner: $reason")
  }

  private fun availableVariants(functionName: String): Sequence<VulkanFunctionVariant> =
    variantsOf(functionName).asSequence().filter { it.requirements.all(isAvailable) }

  private fun variantsOf(functionName: String): List<VulkanFunctionVariant> =
    requireNotNull(variantsByFunction[functionName]) { "The Vulkan core has no function $functionName for a $owner" }
}

private const val VERSION_PREFIX = "VK_VERSION_"

/** Returns the names of all versions of the core that [version] contains, e.g. `VK_VERSION_1_0`. */
internal fun coreVersionNames(version: VulkanApiVersion): Set<String> =
  (0u..version.minor).map { minor -> "$VERSION_PREFIX${version.major}_$minor" }.toSet()

private fun readableName(requirement: String): String =
  if (requirement.startsWith(VERSION_PREFIX)) {
    "Vulkan ${requirement.removePrefix(VERSION_PREFIX).replace('_', '.')}"
  } else {
    requirement
  }
