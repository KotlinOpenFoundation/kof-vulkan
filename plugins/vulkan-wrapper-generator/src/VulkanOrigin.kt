package io.github.kotlinopenfoundation.vulkan.generator

/** What introduced a type, a constant or a function. */
internal sealed interface VulkanOrigin

/** @param version The first version of the core with it, e.g. `1.3`. */
internal data class CoreVersion(val version: String) : VulkanOrigin

/**
 * @param name The extension whose module has the declaration, e.g. `VK_KHR_swapchain`.
 * @param requirements The alternatives of what has to be enabled or supported together,
 * as parts of an extension can need more than the extension, and other extensions can have them, too.
 */
internal data class VulkanExtension(
  val name: String,
  val requirements: List<Set<String>> = listOf(setOf(name)),
) : VulkanOrigin

/** The tag for the KDoc of the declaration. */
internal val VulkanOrigin.sinceTag: String
  get() = when (this) {
    is CoreVersion -> "@since Vulkan $version"
    is VulkanExtension -> "@since " + requirementsText(this)
  }

private fun requirementsText(extension: VulkanExtension): String =
  if (setOf(extension.name) in extension.requirements) {
    "`${extension.name}`"
  } else {
    extension.requirements.joinToString(", or ") { it.joinToString(" with ", transform = ::requirementText) }
  }

private fun requirementText(requirement: String): String =
  if (requirement.startsWith("VK_VERSION_")) {
    "Vulkan ${requirement.removePrefix("VK_VERSION_").replace('_', '.')}"
  } else {
    "`$requirement`"
  }
