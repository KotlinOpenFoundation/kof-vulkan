package io.github.kotlinopenfoundation.vulkan.wrapper

/**
 * Marks declarations that the wrapper modules of Vulkan extensions need from the core.
 *
 * They are public only because `internal` ends at the module.
 * Applications must not use them, as they can change in every release.
 */
@RequiresOptIn(
  message = "This API is only meant for the modules of the Vulkan wrapper and can change in every release.",
  level = RequiresOptIn.Level.ERROR
)
@Retention(AnnotationRetention.BINARY)
@Target(
  AnnotationTarget.CLASS,
  AnnotationTarget.CONSTRUCTOR,
  AnnotationTarget.FUNCTION,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.TYPEALIAS
)
annotation class VulkanModuleApi
