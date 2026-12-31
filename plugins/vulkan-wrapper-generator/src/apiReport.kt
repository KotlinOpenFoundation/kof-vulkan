package io.github.kotlinopenfoundation.vulkan.generator

private val moduleApiFunction = Regex("@VulkanModuleApi\n *(?:override )?fun (?:\\w+\\.)?(\\w+)")

/**
 * Returns a report for reviewing changes of the API of a [module], with what the dump of the compiler does not contain:
 * the names, order and default values of parameters, the C constants, the functions for other modules
 * and what the wrapper leaves out.
 *
 * @param sourcesByFile The generated sources.
 */
internal fun apiReport(module: WrapperModule, sourcesByFile: Map<String, String>): String {
  val loadedFunctions = module.loadedFunctions
  val functionNames = loadedFunctions.map { it.name }.toSet() + hiddenFunctions
  val sections = module.enumTypes.sortedBy { it.name }.map(::enumTypeSection) +
    module.addedConstants.sortedBy { it.name }.map { addedConstantsSection(it, module.feature) } +
    module.handles.sortedBy { it.name }.joinToString("\n") { "handle ${it.name}: ${it.objectTypeConstant}" } +
    module.structs.sortedBy { it.struct.name }
      .map { structSection(it, sourcesByFile.getValue(it.struct.wrapperName)) } +
    module.functions.sortedBy { it.function.name }.map(::functionSection) +
    loadedFunctions.groupBy { it.owner }.toSortedMap()
      .map { (owner, functions) -> tableSection(owner.tableName(module.feature), functions) } +
    omittedChainsSection(module) +
    omittedPartsSection(module) +
    resultMembersSection(module) +
    section("types written by hand", handWrittenTypes intersect module.typeNames) +
    section("types without a wrapper", hiddenTypes intersect module.typeNames) +
    section("functions written by hand", handWrittenFunctions intersect functionNames) +
    section("constants written by hand", handWrittenConstants intersect module.constantNames) +
    section("constants without a wrapper", hiddenConstants intersect module.constantNames)
  return sections.filter { it.isNotEmpty() }.joinToString("\n\n", postfix = "\n")
}

private fun enumTypeSection(type: VulkanEnumType): String {
  val kind = when (type) {
    is VulkanEnum -> "enum"
    is VulkanFlags -> "flags"
  }
  return section("$kind ${type.name}", constantNames(type).map { (constant, name) -> "$name = $constant" })
}

private fun addedConstantsSection(type: VulkanEnumType, feature: VulkanFeature): String {
  val namesByConstant = constantNames(type)
  val constants = type.constants.filter { it.isOf(feature) }
  return section("added to ${type.name}", constants.map { "${namesByConstant.getValue(it.name)} = ${it.name}" })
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

private fun tableSection(tableName: String, functions: List<VulkanFunction>): String {
  val lines = functions.sortedBy { it.name }.map { function ->
    val variants = function.variants.joinToString(" or ") { variant ->
      val alias = if (variant.name == function.name) "" else "${variant.name} with "
      alias + variant.requirements.joinToString(" + ")
    }
    "${function.name}: $variants"
  }
  return section("functions in $tableName", lines)
}

private fun omittedChainsSection(module: WrapperModule): String {
  val structNames = module.allStructs.map { it.name }.toSet()
  val omittedChains = (module.structs.map { it.struct } + module.handWrittenStructs).flatMap { struct ->
    (struct.chain?.extendedStructs.orEmpty() - structNames).map { "${struct.name} in $it" }
  }
  return section("chains left out, as the wrapper does not have the extended struct", omittedChains.toSet())
}

private fun omittedPartsSection(module: WrapperModule): String =
  if (module.omittedParts.isEmpty()) "" else {
    section("parts of extensions left out, as they need extensions of other modules", module.omittedParts)
  }

private fun resultMembersSection(module: WrapperModule): String {
  val structNames = module.structs.map { it.struct.name }.toSet()
  val members = resultMembers.filter { it.substringBefore('.') in structNames }
  return if (members.isEmpty()) "" else section("members left out, as functions return them", members.sorted())
}

private fun section(title: String, names: Set<String>): String = section(title, names.sorted())

private fun section(title: String, lines: List<String>): String =
  (listOf(title) + lines.map { "  $it" }).joinToString("\n")
