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

  val enumTypes = VulkanRegistry.read(registryFile).coreEnumTypes().filter { it.name !in hiddenEnums }
  enumTypes.forEach { type -> (sourceDir / "${type.wrapperName}.kt").writeText(enumTypeSource(type)) }
  println("Generated ${enumTypes.size} Vulkan enums and flags: $sourceDir")
}
