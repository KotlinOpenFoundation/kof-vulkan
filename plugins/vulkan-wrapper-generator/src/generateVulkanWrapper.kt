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

/** Enums of parts of Vulkan that the wrapper does not expose: `sType` and the callbacks of `pAllocator`. */
private val hiddenEnums = setOf("VkStructureType", "VkInternalAllocationType", "VkSystemAllocationScope")

/**
 * Structs that are not needed: Vulkan writes the feedback through a pointer that the wrapper does not expose,
 * and the header is part of the data of a pipeline cache, but not a parameter.
 */
private val hiddenStructs = setOf("VkPipelineCacheHeaderVersionOne", "VkPipelineCreationFeedback")

/** Handles with hand-written classes, as Vulkan functions are called through them. */
private val dispatchableHandles = setOf("VkInstance", "VkPhysicalDevice", "VkDevice", "VkQueue", "VkCommandBuffer")

/** Generates the sources of the Vulkan wrapper from the registry [registryFile] (`vk.xml`) into [sourceDir]. */
@TaskAction
@OptIn(ExperimentalPathApi::class)
fun generateVulkanWrapper(
  @Input registryFile: Path,
  @Output sourceDir: Path,
) {
  // a file of an enum that is not generated anymore would still be compiled
  sourceDir.deleteRecursively()
  sourceDir.createDirectories()

  val registry = VulkanRegistry.read(registryFile)
  val sourcesByClass = enumTypeSources(registry) + handleSources(registry) + structSources(registry)
  sourcesByClass.forEach { (className, source) -> (sourceDir / "$className.kt").writeText(source) }
  println("Generated ${sourcesByClass.size} classes of the Vulkan wrapper: $sourceDir")
}

private fun enumTypeSources(registry: VulkanRegistry): Map<String, String> =
  registry.coreEnumTypes()
    .filter { it.name !in hiddenEnums }
    .associate { it.wrapperName to enumTypeSource(it) }

private fun handleSources(registry: VulkanRegistry): Map<String, String> {
  val objectTypeNames = constantNames(registry.coreEnumTypes().single { it.name == "VkObjectType" })
  val (dispatchable, others) = registry.coreHandles().partition { it.isDispatchable }

  val unknownHandles = dispatchable.map { it.name } - dispatchableHandles
  check(unknownHandles.isEmpty()) { "The dispatchable handles $unknownHandles have no hand-written class" }
  return others.associate { it.wrapperName to handleSource(it, objectTypeNames.getValue(it.objectTypeConstant)) }
}

private fun structSources(registry: VulkanRegistry): Map<String, String> {
  val structs = registry.coreStructs()
  checkStructMemberRules(structs)

  val mapper = StructMemberMapper(registry.coreEnumTypes(), registry.coreHandles(), structs)
  return structs
    .filter { it.name !in hiddenStructs && mapper.isSupported(it) }
    .associate { it.wrapperName to structSource(it, mapper.propertiesOf(it)) }
}
