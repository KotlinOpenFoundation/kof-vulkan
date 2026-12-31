package io.github.kotlinopenfoundation.vulkan.generator

/** The suffixes of extensions in the wrapper, which are written with capital letters. */
private val extensionSuffixes = listOf("KHR", "EXT")

/** Returns the Kotlin name of a C type, e.g. `VulkanPresentMode` for `VkPresentModeKHR`. */
internal fun wrapperNameOf(typeName: String): String = "Vulkan" + typeName.removePrefix("Vk").removeSuffix("KHR")

/** Returns the suffix of the extension that defines the C type or constant, or an empty text for those of the core. */
internal fun extensionSuffixOf(name: String): String = extensionSuffixes.find(name::endsWith).orEmpty()

/**
 * Fails if classes or constants have the same Kotlin name in the [registry], which has to contain all features,
 * as all modules use the same packages.
 */
internal fun checkUniqueNames(registry: VulkanRegistry) {
  val enumTypes = registry.enumTypes()
  // fails for constants of a type with the same name
  enumTypes.forEach(::constantNames)

  val names = enumTypes.map { it.wrapperName } +
    registry.handles().map { it.wrapperName } +
    registry.structs().map { it.wrapperName }
  val duplicates = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
  check(duplicates.isEmpty()) { "Several Vulkan types have the Kotlin names $duplicates" }
}
