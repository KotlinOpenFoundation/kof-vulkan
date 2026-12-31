package io.github.kotlinopenfoundation.vulkan.generator

// Constants that belong to no enum

/** Constants with a hand-written declaration. */
internal val handWrittenConstants = setOf(
  "VK_EXT_DEBUG_UTILS_EXTENSION_NAME",
  "VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME",
  "VK_KHR_SURFACE_EXTENSION_NAME",
  "VK_KHR_SWAPCHAIN_EXTENSION_NAME",
  "VK_LOD_CLAMP_NONE",
  "VK_REMAINING_ARRAY_LAYERS",
  "VK_REMAINING_MIP_LEVELS",
  "VK_WHOLE_SIZE",
)

/** Constants that the wrapper does not have. */
internal val hiddenConstants = setOf(
  // the values of `Boolean`
  "VK_FALSE",
  "VK_TRUE",
  // constants of the classes for indices
  "VK_ATTACHMENT_UNUSED",
  "VK_QUEUE_FAMILY_EXTERNAL",
  "VK_QUEUE_FAMILY_IGNORED",
  "VK_SUBPASS_EXTERNAL",
  // the sizes of C arrays, which are strings, lists and arrays with their own size in the wrapper
  "VK_LUID_SIZE",
  "VK_MAX_DESCRIPTION_SIZE",
  "VK_MAX_DEVICE_GROUP_SIZE",
  "VK_MAX_DRIVER_INFO_SIZE",
  "VK_MAX_DRIVER_NAME_SIZE",
  "VK_MAX_EXTENSION_NAME_SIZE",
  "VK_MAX_GLOBAL_PRIORITY_SIZE",
  "VK_MAX_MEMORY_HEAPS",
  "VK_MAX_MEMORY_TYPES",
  "VK_MAX_PHYSICAL_DEVICE_NAME_SIZE",
  "VK_UUID_SIZE",
  // the versions of the texts of extensions
  "VK_EXT_DEBUG_UTILS_SPEC_VERSION",
  "VK_KHR_PORTABILITY_ENUMERATION_SPEC_VERSION",
  "VK_KHR_SURFACE_SPEC_VERSION",
  "VK_KHR_SWAPCHAIN_SPEC_VERSION",
)

/** Fails if one of the [constantNames] has no rule, so that no constant is left out unnoticed. */
internal fun checkForUnknownConstants(constantNames: Set<String>) {
  val unknown = constantNames - handWrittenConstants - hiddenConstants
  check(unknown.isEmpty()) { "Vulkan has the constants $unknown, for which the generator has no rules" }
}

/** Fails if a rule belongs to none of the [constantNames] of all features, e.g. as the constant was removed. */
internal fun checkConstantRules(constantNames: Set<String>) {
  val unknown = handWrittenConstants + hiddenConstants - constantNames
  check(unknown.isEmpty()) { "Vulkan has no constants $unknown, for which the generator has rules" }
}
