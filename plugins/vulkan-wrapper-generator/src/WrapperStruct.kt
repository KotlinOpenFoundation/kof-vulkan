package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A struct of the wrapper that is generated.
 *
 * @param properties The properties except the chain.
 * @param isReadable Whether the C struct can be converted to Kotlin.
 * @param extendedStructs The structs of all modules that can have this one in their chain.
 */
internal data class WrapperStruct(
  val struct: VulkanStruct,
  val properties: List<StructProperty>,
  val isReadable: Boolean,
  val extendedStructs: List<VulkanStruct>,
)

/**
 * Returns what is generated for the [structs] without a hand-written class.
 *
 * @param allStructs The structs of all modules, as a struct can also extend those of other modules.
 */
internal fun wrapperStructs(
  mapper: StructMemberMapper,
  structs: List<VulkanStruct>,
  allStructs: List<VulkanStruct>,
): List<WrapperStruct> {
  val generatedStructs = structs.filter { it.name !in handWrittenTypes }
  val unsupported = generatedStructs.filterNot(mapper::isSupported).map { it.name }
  check(unsupported.isEmpty()) { "The generator does not support the structs $unsupported" }

  return generatedStructs.map { struct ->
    val extendedStructNames = struct.chain?.extendedStructs.orEmpty()
    WrapperStruct(
      struct,
      properties = mapper.propertiesOf(struct),
      isReadable = mapper.isReadable(struct),
      extendedStructs = allStructs.filter { it.name in extendedStructNames },
    )
  }
}
