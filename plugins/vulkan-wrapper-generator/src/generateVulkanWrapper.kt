package io.github.kotlinopenfoundation.vulkan.generator

import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
import kotlin.io.path.writeText

/**
 * Generates the sources of the Vulkan wrapper from the registry [registryFile] (`vk.xml`) into [sourceDir],
 * and a report of their API into [reportFile].
 */
@TaskAction
@OptIn(ExperimentalPathApi::class)
fun generateVulkanWrapper(
  @Input registryFile: Path,
  @Output sourceDir: Path,
  @Output reportFile: Path,
) {
  // a file of an enum that is not generated anymore would still be compiled
  sourceDir.deleteRecursively()
  sourceDir.createDirectories()

  val registry = VulkanRegistry.read(registryFile)
  checkTypeRules(registry.coreTypeNames())
  checkForUnknownTypes(registry)
  checkConstantRules(registry.coreConstantNames())

  val enumTypes = registry.coreEnumTypes().filter { it.name !in hiddenTypes }
  val handles = registry.coreHandles().filter { !it.isDispatchable }
  val coreStructs = registry.coreStructs().filter { it.name !in hiddenTypes }
  val coreFunctions = registry.coreFunctions()
  val membersByKey = membersByKey(coreStructs, coreFunctions)
  checkMemberRules(membersByKey)
  checkIndexMembers(membersByKey)
  checkHandWrittenChains(coreStructs)
  checkFunctionRules(coreFunctions)

  val memberMapper = StructMemberMapper(registry.coreEnumTypes(), registry.coreHandles(), coreStructs)
  val structs = wrapperStructs(memberMapper, coreStructs)
  val loadedFunctions = coreFunctions.filter { it.name !in hiddenFunctions }
  val functions = loadedFunctions.filter { it.name !in handWrittenFunctions }
    .map(FunctionMapper(memberMapper, coreStructs)::wrapperFunctionOf)

  val sourcesByClass = uniqueByClass(
    enumTypes.map { it.wrapperName to enumTypeSource(it) } +
      handleSources(registry, handles) +
      structs.map { it.struct.wrapperName to structSource(it) } +
      chainSources(coreStructs) +
      VulkanFunctionOwner.entries.map { owner ->
        owner.tableName to functionTableSource(owner, loadedFunctions.filter { it.owner == owner })
      } +
      functionSources(registry, functions),
  )
  sourcesByClass.forEach { (className, source) -> (sourceDir / "$className.kt").writeText(source) }
  reportFile.writeText(apiReport(enumTypes, handles, structs, coreStructs, loadedFunctions, functions, sourcesByClass))
  println("Generated ${sourcesByClass.size} files of the Vulkan wrapper: $sourceDir")
}

/** Returns the [sources] by the name of their class, and fails if one would replace another. */
internal fun uniqueByClass(sources: List<Pair<String, String>>): Map<String, String> {
  val duplicates = sources.groupingBy { (className, _) -> className }.eachCount().filterValues { it > 1 }.keys
  check(duplicates.isEmpty()) { "Several Vulkan types have the Kotlin class names $duplicates" }
  return sources.toMap()
}

/** Returns a file for each type of the first parameter, e.g. `commandBufferFunctions`. */
private fun functionSources(registry: VulkanRegistry, functions: List<WrapperFunction>): List<Pair<String, String>> {
  val resultNames = constantNames(registry.coreEnumTypes().single { it.name == "VkResult" })
  val functionsByFile = functions.groupBy { (function) ->
    val type = if (function.owner == VulkanFunctionOwner.Loader) "Loader" else function.parameters.first().typeName
    type.removePrefix("Vk").replaceFirstChar(Char::lowercase) + "Functions"
  }
  return functionsByFile.map { (fileName, functions) -> fileName to functionsSource(functions, resultNames) }
}

private fun handleSources(registry: VulkanRegistry, handles: List<VulkanHandle>): List<Pair<String, String>> {
  val objectTypeNames = constantNames(registry.coreEnumTypes().single { it.name == "VkObjectType" })
  return handles.map { it.wrapperName to handleSource(it, objectTypeNames.getValue(it.objectTypeConstant)) }
}

private fun structSource(wrapperStruct: WrapperStruct): String {
  val (struct, properties, isReadable, extendedStructs) = wrapperStruct
  return structSource(struct, properties, isReadable, extendedStructs)
}

private fun chainSources(coreStructs: List<VulkanStruct>): List<Pair<String, String>> {
  val extensibleStructs = coreStructs.filter { it.chain?.isExtensible == true }
  return extensibleStructs.map { it.extensionInterface to extensionInterfaceSource(it) } +
    ("VulkanRawStruct" to rawStructSource(extensibleStructs))
}
