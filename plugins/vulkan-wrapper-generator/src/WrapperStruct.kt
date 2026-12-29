package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A struct of the wrapper that is generated.
 *
 * @param properties The properties except the chain.
 * @param isReadable Whether the C struct can be converted to Kotlin.
 * @param extendedStructs The structs of the wrapper that can have this one in their chain.
 */
internal data class WrapperStruct(
  val struct: VulkanStruct,
  val properties: List<StructProperty>,
  val isReadable: Boolean,
  val extendedStructs: List<VulkanStruct>,
)

/** Returns what is generated for the [coreStructs] without a hand-written class. */
internal fun wrapperStructs(registry: VulkanRegistry, coreStructs: List<VulkanStruct>): List<WrapperStruct> {
  val mapper = StructMemberMapper(registry.coreEnumTypes(), registry.coreHandles(), coreStructs)
  val generatedStructs = coreStructs.filter { it.name !in handWrittenTypes }
  val unsupported = generatedStructs.filterNot(mapper::isSupported).map { it.name }
  check(unsupported.isEmpty()) { "The generator does not support the structs $unsupported" }

  return generatedStructs.map { struct ->
    val extendedStructNames = struct.chain?.extendedStructs.orEmpty()
    WrapperStruct(
      struct,
      properties = mapper.propertiesOf(struct),
      isReadable = mapper.isReadable(struct),
      extendedStructs = coreStructs.filter { it.name in extendedStructNames },
    )
  }
}
