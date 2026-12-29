package io.github.kotlinopenfoundation.vulkan.generator

/**
 * Returns the Kotlin source file with the inline value class for [handle], which must not be dispatchable.
 *
 * @param objectTypeName The name of the constant of `VulkanObjectType` for this handle.
 */
internal fun handleSource(handle: VulkanHandle, objectTypeName: String): String {
  require(!handle.isDispatchable) { "The dispatchable handle ${handle.name} needs more than a pointer" }
  val className = handle.wrapperName

  return generatedFile(
    packageName = "$WRAPPER_PACKAGE.handles",
    imports = listOf(
      "$WRAPPER_PACKAGE.VulkanModuleApi",
      "$WRAPPER_PACKAGE.VulkanNativeInterop",
      "$WRAPPER_PACKAGE.enums.VulkanObjectType",
      "kotlinx.cinterop.toLong",
    ),
    optIns = listOf("VulkanModuleApi", "VulkanNativeInterop"),
    declarations = """
      |/**
      | * Handle of a ${referenceLink(handle.name)}.
      | *
      | * It must not be used after its object was destroyed.
      | *
      | * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
      | * @since Vulkan ${handle.sinceVersion}
      | */
      |inline value class $className @VulkanNativeInterop constructor(
      |  @property:VulkanNativeInterop val nativePointer: ${handle.name},
      |) : VulkanObject {
      |
      |  override val objectType: VulkanObjectType get() = VulkanObjectType.$objectTypeName
      |
      |  @VulkanNativeInterop
      |  override val objectHandle: ULong get() = nativePointer.toLong().toULong()
      |}""".trimMargin(),
  )
}
