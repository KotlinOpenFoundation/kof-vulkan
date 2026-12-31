package io.github.kotlinopenfoundation.vulkan.generator

/** The suffixes of extensions in the wrapper, which are written with capital letters. */
private val extensionSuffixes = listOf("KHR", "EXT")

/** Returns the Kotlin name of a C type, e.g. `VulkanPresentMode` for `VkPresentModeKHR`. */
internal fun wrapperNameOf(typeName: String): String = "Vulkan" + typeName.removePrefix("Vk").removeSuffix("KHR")

/** Returns the suffix of the extension that defines the C type or constant, or an empty text for those of the core. */
internal fun extensionSuffixOf(name: String): String = extensionSuffixes.find(name::endsWith).orEmpty()
