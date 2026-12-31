package io.github.kotlinopenfoundation.vulkan.generator

/**
 * Returns the Kotlin sources of the [module] by the names of their files.
 *
 * @param usableEnumTypes The enums and flags that the module can use, with all constants.
 */
internal fun moduleSources(module: WrapperModule, usableEnumTypes: List<VulkanEnumType>): Map<String, String> =
  uniqueByFile(
    module.enumTypes.map { it.wrapperName to enumTypeSource(it, module.typeWithAllConstants(it)) } +
      addedConstantSources(module) +
      handleSources(module, usableEnumTypes) +
      module.structs.map { it.struct.wrapperName to structSource(it) } +
      chainSources(module) +
      functionTableSources(module) +
      functionSources(module, usableEnumTypes),
  )

/** The names of constants that other modules add are part of the class, so that errors do not show their numbers. */
private fun WrapperModule.typeWithAllConstants(type: VulkanEnumType): VulkanEnumType =
  allEnumTypes.single { it.name == type.name }

/** Returns the [sources] by the name of their file, and fails if one would replace another. */
internal fun uniqueByFile(sources: List<Pair<String, String>>): Map<String, String> {
  val duplicates = sources.groupingBy { (fileName, _) -> fileName }.eachCount().filterValues { it > 1 }.keys
  check(duplicates.isEmpty()) { "Several Vulkan types have the Kotlin names $duplicates" }
  return sources.toMap()
}

private fun addedConstantSources(module: WrapperModule): List<Pair<String, String>> =
  if (module.addedConstants.isEmpty()) emptyList() else {
    listOf("addedConstants" to addedConstantsSource(module.addedConstants, module.feature))
  }

private fun handleSources(module: WrapperModule, enumTypes: List<VulkanEnumType>): List<Pair<String, String>> {
  val objectTypeNames = constantNames(enumTypes.single { it.name == "VkObjectType" })
  return module.handles.map { it.wrapperName to handleSource(it, objectTypeNames.getValue(it.objectTypeConstant)) }
}

private fun structSource(wrapperStruct: WrapperStruct): String {
  val (struct, properties, isReadable, extendedStructs) = wrapperStruct
  return structSource(struct, properties, isReadable, extendedStructs)
}

/** The core has the interfaces for the chains of all modules, as its structs can also extend those of extensions. */
private fun chainSources(module: WrapperModule): List<Pair<String, String>> {
  if (module.feature != VulkanFeature.Core) return emptyList()

  val extensibleStructs = module.allStructs
    .filter { it.chain?.isExtensible == true && it.name !in structsWithoutChain }
  return extensibleStructs.map { it.extensionInterface to extensionInterfaceSource(it) } +
    ("VulkanRawStruct" to rawStructSource(extensibleStructs))
}

private fun functionTableSources(module: WrapperModule): List<Pair<String, String>> =
  module.loadedFunctions.groupBy { it.owner }.map { (owner, functions) ->
    owner.tableName(module.feature) to functionTableSource(module.feature, owner, functions)
  }

/** Returns a file for each type of the first parameter, e.g. `commandBufferFunctions`. */
private fun functionSources(module: WrapperModule, enumTypes: List<VulkanEnumType>): List<Pair<String, String>> {
  val resultNames = constantNames(enumTypes.single { it.name == "VkResult" })
  val functionsByFile = module.functions.groupBy { (function) ->
    val type = if (function.owner == VulkanFunctionOwner.Loader) "Loader" else function.parameters.first().typeName
    type.removePrefix("Vk").replaceFirstChar(Char::lowercase) + "Functions"
  }
  return functionsByFile.map { (fileName, functions) -> fileName to functionsSource(functions, resultNames) }
}
