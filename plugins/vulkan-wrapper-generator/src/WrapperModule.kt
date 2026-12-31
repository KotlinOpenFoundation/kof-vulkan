package io.github.kotlinopenfoundation.vulkan.generator

/**
 * What a module of the wrapper contains.
 *
 * @param addedConstants The types of other modules to which this one adds constants, with all of their constants.
 * @param allEnumTypes The enums and flags of all modules, with the constants of all modules.
 * @param structs The structs with generated classes.
 * @param handWrittenStructs The structs of the module with hand-written classes.
 * @param allStructs The structs of all modules.
 * @param loadedFunctions The functions of Vulkan that the module loads.
 * @param functions The functions that are generated.
 * @param typeNames The names of all types that Vulkan defines for the feature, also of those without a wrapper.
 * @param constantNames The names of all constants that Vulkan defines for the feature and that belong to no enum.
 * @param omittedParts What the wrapper leaves out, as it needs extensions of several modules or without a module.
 */
internal data class WrapperModule(
  val feature: VulkanFeature,
  val enumTypes: List<VulkanEnumType> = emptyList(),
  val addedConstants: List<VulkanEnumType> = emptyList(),
  val allEnumTypes: List<VulkanEnumType> = emptyList(),
  val handles: List<VulkanHandle> = emptyList(),
  val structs: List<WrapperStruct> = emptyList(),
  val handWrittenStructs: List<VulkanStruct> = emptyList(),
  val allStructs: List<VulkanStruct> = emptyList(),
  val loadedFunctions: List<VulkanFunction> = emptyList(),
  val functions: List<WrapperFunction> = emptyList(),
  val typeNames: Set<String> = emptySet(),
  val constantNames: Set<String> = emptySet(),
  val omittedParts: List<String> = emptyList(),
)

/** Maps what the [registry] contains for the [feature] to the module of the wrapper. */
internal fun wrapperModuleOf(registry: VulkanRegistry, feature: VulkanFeature): WrapperModule {
  val ownRegistry = registry.limitedTo(setOf(feature))
  // the types that the module can use
  val usableRegistry = registry.limitedTo(setOf(VulkanFeature.Core, feature))
  val usableEnumTypes = usableRegistry.enumTypes()
  val usableStructs = structsOf(usableRegistry)
  val completeRegistry = registry.limitedTo(VulkanFeature.entries.toSet())
  val allStructs = structsOf(completeRegistry)

  val enumTypes = ownRegistry.enumTypes().filter { it.name !in hiddenTypes }
  val ownStructs = structsOf(ownRegistry)
  val loadedFunctions = ownRegistry.functions().filter { it.name !in hiddenFunctions }
  checkIndexMembers(membersByKey(ownStructs, loadedFunctions))

  val memberMapper = StructMemberMapper(usableEnumTypes, usableRegistry.handles(), usableStructs)
  val functionMapper = FunctionMapper(feature, memberMapper, usableStructs)
  return WrapperModule(
    feature = feature,
    enumTypes = enumTypes,
    addedConstants = (usableEnumTypes - enumTypes.toSet()).filter { type ->
      type.name !in hiddenTypes && type.constants.any { it.isOf(feature) }
    },
    allEnumTypes = completeRegistry.enumTypes(),
    handles = ownRegistry.handles().filter { !it.isDispatchable },
    structs = wrapperStructs(memberMapper, ownStructs, allStructs),
    handWrittenStructs = ownStructs.filter { it.name in handWrittenTypes },
    allStructs = allStructs,
    loadedFunctions = loadedFunctions,
    functions = loadedFunctions.filter { it.name !in handWrittenFunctions }.map(functionMapper::wrapperFunctionOf),
    typeNames = ownRegistry.typeNames(),
    constantNames = ownRegistry.constantNames(),
    omittedParts = ownRegistry.omittedParts(),
  )
}

private fun structsOf(registry: VulkanRegistry): List<VulkanStruct> =
  registry.structs().filter { it.name !in hiddenTypes }

/** Whether the constant comes from an extension of the [feature]. */
internal fun VulkanConstant.isOf(feature: VulkanFeature): Boolean =
  origin is VulkanExtension && origin.name in feature.extensions
