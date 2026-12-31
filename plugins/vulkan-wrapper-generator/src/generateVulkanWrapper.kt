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
 * Generates the sources of a module of the Vulkan wrapper from the registry [registryFile] (`vk.xml`)
 * into [sourceDir], and a report of their API into [reportFile].
 *
 * @param featureName What the module contains, see [VulkanFeature].
 */
@TaskAction
@OptIn(ExperimentalPathApi::class)
fun generateVulkanWrapper(
  featureName: String,
  @Input registryFile: Path,
  @Output sourceDir: Path,
  @Output reportFile: Path,
) {
  // a file of an enum that is not generated anymore would still be compiled
  sourceDir.deleteRecursively()
  sourceDir.createDirectories()

  val feature = vulkanFeatureOf(featureName)
  val registry = VulkanRegistry.read(registryFile)
  checkRules(registry.limitedTo(VulkanFeature.entries.toSet()))
  checkForUnknownTypes(registry.limitedTo(setOf(feature)))
  checkForUnknownConstants(registry.limitedTo(setOf(feature)).constantNames())

  val module = wrapperModuleOf(registry, feature)
  val usableEnumTypes = registry.limitedTo(setOf(VulkanFeature.Core, feature)).enumTypes()
  val sourcesByFile = moduleSources(module, usableEnumTypes)
  sourcesByFile.forEach { (fileName, source) -> (sourceDir / "$fileName.kt").writeText(source) }
  reportFile.writeText(apiReport(module, sourcesByFile))
  println("Generated ${sourcesByFile.size} files of the Vulkan wrapper: $sourceDir")
}

/** Fails if a rule of the generator matches nothing in the [registry], which has to contain all features. */
private fun checkRules(registry: VulkanRegistry) {
  val structs = registry.structs()
  val functions = registry.functions()
  checkTypeRules(registry.typeNames())
  checkConstantRules(registry.constantNames())
  checkMemberRules(membersByKey(structs, functions))
  checkHandWrittenChains(structs.filter { it.name !in hiddenTypes })
  checkFunctionRules(functions)
  checkUniqueNames(registry)
}
