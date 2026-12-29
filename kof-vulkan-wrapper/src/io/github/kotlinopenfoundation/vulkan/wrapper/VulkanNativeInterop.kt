package io.github.kotlinopenfoundation.vulkan.wrapper

/**
 * Marks wrapper APIs that expose native pointers or other values of the C bindings.
 *
 * They are meant for using the wrapper together with the C bindings or other libraries, e.g. GLFW.
 * APIs exposing C interop types additionally require opting in to `kotlinx.cinterop.ExperimentalForeignApi`.
 * The rest of the wrapper API is usable without any C interop types.
 */
@RequiresOptIn(
  message = "This API is meant for interoperating with native code. Opt in with @OptIn(VulkanNativeInterop::class).",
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
annotation class VulkanNativeInterop
