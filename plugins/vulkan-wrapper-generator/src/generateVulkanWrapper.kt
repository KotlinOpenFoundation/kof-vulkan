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

/** Structs that the wrapper does not have, although they are part of the core. */
private val hiddenStructs = setOf(
  // function pointers are not exposed
  "VkAllocationCallbacks",
  // only for C code that handles any chain
  "VkBaseInStructure",
  "VkBaseOutStructure",
  // Vulkan writes to memory that they point to, so they can only be used as raw structs
  "VkBindMemoryStatus",
  "VkPipelineCreationFeedback",
  "VkPipelineCreationFeedbackCreateInfo",
  // part of the data of a pipeline cache, but not a parameter
  "VkPipelineCacheHeaderVersionOne",
)

/** Structs that need hand-written classes, and those that contain them. */
private val missingStructs = setOf(
  "VkCopyImageToMemoryInfo",
  "VkCopyMemoryToImageInfo",
  "VkGraphicsPipelineCreateInfo",
  "VkImageToMemoryCopy",
  "VkMemoryToImageCopy",
  "VkPhysicalDeviceGroupProperties",
  "VkPhysicalDeviceHostImageCopyProperties",
  "VkPhysicalDeviceVulkan14Properties",
  "VkPipelineMultisampleStateCreateInfo",
  "VkPushDescriptorSetInfo",
  "VkPushDescriptorSetWithTemplateInfo",
  "VkShaderModuleCreateInfo",
  "VkWriteDescriptorSet",
)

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
  val structs = registry.coreStructs().filter { it.name !in hiddenStructs }
  checkStructMemberRules(structs)

  val mapper = StructMemberMapper(registry.coreEnumTypes(), registry.coreHandles(), structs)
  val (supported, unsupported) = structs.partition(mapper::isSupported)
  val unsupportedNames = unsupported.map { it.name }.toSet()
  check(unsupportedNames == missingStructs) {
    "The generator does not support the structs ${unsupportedNames - missingStructs}, " +
      "and unexpectedly supports ${missingStructs - unsupportedNames}"
  }

  val extensibleStructs = structs.filter { it.chain?.isExtensible == true }
  return supported.associate { it.wrapperName to structSource(it, mapper, extensibleStructs) } +
    extensibleStructs.associate { it.extensionInterface to extensionInterfaceSource(it) } +
    ("VulkanRawStruct" to rawStructSource(extensibleStructs))
}

private fun structSource(
  struct: VulkanStruct,
  mapper: StructMemberMapper,
  extensibleStructs: List<VulkanStruct>,
): String {
  val extendedStructNames = struct.chain?.extendedStructs.orEmpty()
  return structSource(
    struct,
    properties = mapper.propertiesOf(struct),
    isReadable = mapper.isReadable(struct),
    extendedStructs = extensibleStructs.filter { it.name in extendedStructNames },
  )
}
