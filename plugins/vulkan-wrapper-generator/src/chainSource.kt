package io.github.kotlinopenfoundation.vulkan.generator

/** The name of the interface of the structs that can be in the chain of this one. */
internal val VulkanStruct.extensionInterface: String get() = "${wrapperName}Extension"

/** Returns the Kotlin source file with the interface of the structs that can be in the chain of [struct]. */
internal fun extensionInterfaceSource(struct: VulkanStruct): String {
  // structs that are only returned are never copied to C, so the structs in their chain do not have to be either
  val supertype = if (struct.isReturnedOnly) "" else " : VulkanChainElement"
  return generatedFile(
    packageName = "$WRAPPER_PACKAGE.structs",
    imports = listOf("$WRAPPER_PACKAGE.VulkanModuleApi"),
    optIns = listOf("VulkanModuleApi"),
    declarations = """
      |/** A struct that can be in the chain of ${referenceLink(struct.name)}. */
      |@SubclassOptInRequired(VulkanModuleApi::class)
      |interface ${struct.extensionInterface}$supertype""".trimMargin(),
  )
}

/** Returns the Kotlin source file with the class for native structs in the chains of all [extensibleStructs]. */
internal fun rawStructSource(extensibleStructs: List<VulkanStruct>): String = generatedFile(
  packageName = "$WRAPPER_PACKAGE.structs",
  imports = listOf(
    "$WRAPPER_PACKAGE.*",
    "$WRAPPER_PACKAGE.memory.ScratchBuffer",
    "kotlinx.cinterop.COpaquePointer",
    "kotlinx.cinterop.CPointer",
    "kotlinx.cinterop.reinterpret",
  ),
  optIns = listOf("VulkanModuleApi", "VulkanNativeInterop"),
  declarations = """
    |/**
    | * A struct in native memory, for structs that this wrapper does not have.
    | *
    | * It can be passed to Vulkan in a chain, or used as a key to let Vulkan fill it.
    | * The wrapper overwrites its `pNext`, which is `null` after the call, so it can only be used once in a call.
    | * Several threads must not use it at the same time, also not in different structs.
    | * As a key it can therefore not be used for a list, whose elements each need a struct.
    | *
    | * @param nativePointer Points to a single struct with its `sType`, and has to be valid until the call returns.
    | */
    |@VulkanNativeInterop
    |class VulkanRawStruct(val nativePointer: COpaquePointer) :
    |  VulkanChainElement,
    |  VulkanChainKey<VulkanRawStruct>,
    |${extensibleStructs.joinToString(",\n") { "  ${it.extensionInterface}" }} {
    |
    |  @VulkanModuleApi
    |  override fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> = unlinkedStruct(scratch)
    |
    |  @VulkanModuleApi
    |  override fun allocate(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> = unlinkedStruct(scratch)
    |
    |  @VulkanModuleApi
    |  override fun read(native: CPointer<VkBaseOutStructure>): VulkanRawStruct = this
    |
    |  @VulkanModuleApi
    |  override fun findIn(structs: List<Any>): VulkanRawStruct? = takeIf { structs.any { it === this } }
    |
    |  override fun toString(): String = "VulkanRawStruct(nativePointer=${'$'}nativePointer)"
    |
    |  private fun unlinkedStruct(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> {
    |    val struct = nativePointer.reinterpret<VkBaseOutStructure>()
    |    scratch.useOnce(struct)
    |    return struct
    |  }
    |}""".trimMargin(),
)
