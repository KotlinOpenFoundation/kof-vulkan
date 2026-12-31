package io.github.kotlinopenfoundation.vulkan.generator

/**
 * What a module of the wrapper contains.
 *
 * All modules depend on that of the [Core] and on no other one.
 *
 * @param settingName The name in the `module.yaml` of the module.
 * @param extensions The extensions in the module. Each one belongs to a single feature.
 * @param classPrefix Distinguishes classes that several modules have, as all of them use the same packages.
 */
internal enum class VulkanFeature(val settingName: String, val extensions: Set<String>, val classPrefix: String) {
  // applications on macOS cannot use Vulkan without the extension
  Core("core", setOf("VK_KHR_portability_enumeration"), classPrefix = ""),
  Debug("debug", setOf("VK_EXT_debug_utils"), classPrefix = "Debug"),
  Swapchain("swapchain", setOf("VK_KHR_surface", "VK_KHR_swapchain"), classPrefix = "Swapchain"),
}

internal fun vulkanFeatureOf(settingName: String): VulkanFeature =
  requireNotNull(VulkanFeature.entries.find { it.settingName == settingName }) {
    "The generator has no feature '$settingName', only ${VulkanFeature.entries.map { it.settingName }}"
  }
