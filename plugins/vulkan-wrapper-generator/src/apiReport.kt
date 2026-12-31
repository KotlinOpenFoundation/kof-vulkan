package io.github.kotlinopenfoundation.vulkan.generator

private val moduleApiFunction = Regex("@VulkanModuleApi\n *(?:override )?fun (?:\\w+\\.)?(\\w+)")

/**
 * Returns a report for reviewing changes of the generated API, with what the ABI dump of the compiler does not contain:
 * the names, order and default values of parameters, the C constants, the functions for other modules
 * and what the wrapper leaves out.
 *
 * @param structs The structs with generated classes.
 * @param coreStructs All structs that the wrapper has, also with hand-written classes.
 * @param loadedFunctions The functions of Vulkan that the wrapper loads.
 * @param functions The functions that are generated.
 * @param sourcesByClass The generated sources.
 */
internal fun apiReport(
  enumTypes: List<VulkanEnumType>,
  handles: List<VulkanHandle>,
  structs: List<WrapperStruct>,
  coreStructs: List<VulkanStruct>,
  loadedFunctions: List<VulkanFunction>,
  functions: List<WrapperFunction>,
  sourcesByClass: Map<String, String>,
): String {
  val sections = enumTypes.sortedBy { it.name }.map(::enumTypeSection) +
    handles.sortedBy { it.name }.joinToString("\n") { "handle ${it.name}: ${it.objectTypeConstant}" } +
    structs.sortedBy { it.struct.name }.map { structSection(it, sourcesByClass.getValue(it.struct.wrapperName)) } +
    functions.sortedBy { it.function.name }.map(::functionSection) +
    VulkanFunctionOwner.entries.map { owner -> tableSection(owner, loadedFunctions.filter { it.owner == owner }) } +
    omittedChainsSection(coreStructs) +
    section("types written by hand", handWrittenTypes.sorted()) +
    section("types without a wrapper", hiddenTypes.sorted()) +
    section("functions written by hand", handWrittenFunctions.sorted()) +
    section("constants written by hand", handWrittenConstants.sorted()) +
    section("constants without a wrapper", hiddenConstants.sorted())
  return sections.joinToString("\n\n", postfix = "\n")
}

private fun enumTypeSection(type: VulkanEnumType): String {
  val kind = when (type) {
    is VulkanEnum -> "enum"
    is VulkanFlags -> "flags"
  }
  return section("$kind ${type.name}", constantNames(type).map { (constant, name) -> "$name = $constant" })
}

private fun structSection(wrapperStruct: WrapperStruct, source: String): String {
  val struct = wrapperStruct.struct
  val structureType = struct.chain?.let { ": ${it.structureType}" }.orEmpty()
  val parameters = allProperties(struct, wrapperStruct.properties).map { property ->
    "${property.name}: ${property.type}" + property.defaultValue?.let { " = $it" }.orEmpty()
  }
  val functions = moduleApiFunction.findAll(source).map { "@VulkanModuleApi ${it.groupValues[1]}" }
  return section("struct ${struct.name}$structureType", parameters + functions)
}

private fun functionSection(wrapperFunction: WrapperFunction): String {
  val returnType = wrapperFunction.returnType?.let { ": $it" }.orEmpty()
  return section(
    "function ${wrapperFunction.function.name}$returnType",
    wrapperFunction.parameters.map { it.declaration },
  )
}

private fun tableSection(owner: VulkanFunctionOwner, functions: List<VulkanFunction>): String {
  val lines = functions.sortedBy { it.name }.map { function ->
    val variants = function.variants.joinToString(" or ") { variant ->
      val alias = if (variant.name == function.name) "" else "${variant.name} with "
      alias + variant.requirements.joinToString(" + ")
    }
    "${function.name}: $variants"
  }
  return section("functions in ${owner.tableName}", lines)
}

private fun omittedChainsSection(coreStructs: List<VulkanStruct>): String {
  val structNames = coreStructs.map { it.name }.toSet()
  val omittedChains = coreStructs.flatMap { struct ->
    (struct.chain?.extendedStructs.orEmpty() - structNames).map { "${struct.name} in $it" }
  }
  return section("chains left out, as the wrapper does not have the extended struct", omittedChains.sorted())
}

private fun section(title: String, lines: List<String>): String =
  (listOf(title) + lines.map { "  $it" }).joinToString("\n")
