package io.github.kotlinopenfoundation.vulkan.generator

// Which types of the core are not generated

/** Structs and unions with hand-written classes. */
internal val handWrittenTypes = setOf(
  "VkClearColorValue",
  "VkClearValue",
  // the handles of its physical devices need an instance
  "VkPhysicalDeviceGroupProperties",
  // the size of its code is in bytes, although the code consists of larger numbers
  "VkShaderModuleCreateInfo",
  // its type determines which of its lists is used
  "VkWriteDescriptorSet",
)

/** The structs whose chain can contain a struct with a hand-written class, which has to implement their interfaces. */
internal val handWrittenChains = mapOf(
  "VkShaderModuleCreateInfo" to setOf("VkPipelineShaderStageCreateInfo"),
)

/** Handles with hand-written classes, as Vulkan functions are called through them. */
internal val dispatchableHandles = setOf("VkInstance", "VkPhysicalDevice", "VkDevice", "VkQueue", "VkCommandBuffer")

/** Types that the wrapper does not have, although they are part of the core. */
internal val hiddenTypes = setOf(
  // the wrapper sets `sType`
  "VkStructureType",
  // function pointers are not exposed
  "PFN_vkAllocationFunction",
  "PFN_vkFreeFunction",
  "PFN_vkInternalAllocationNotification",
  "PFN_vkInternalFreeNotification",
  "PFN_vkReallocationFunction",
  "PFN_vkVoidFunction",
  "VkAllocationCallbacks",
  "VkInternalAllocationType",
  "VkSystemAllocationScope",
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

/** Fails if the core has a type that is neither generated nor in the rules, so that no type is left out unnoticed. */
internal fun checkForUnknownTypes(registry: VulkanRegistry) {
  val dispatchable = registry.coreHandles().filter { it.isDispatchable }.map { it.name }
  val unknown = (registry.otherCoreTypeNames() - handWrittenTypes - hiddenTypes) + (dispatchable - dispatchableHandles)
  check(unknown.isEmpty()) { "The Vulkan core has the types $unknown, for which the generator has no rules" }
}

/** Fails if a rule belongs to none of the [coreTypeNames], e.g. as the type was removed. */
internal fun checkTypeRules(coreTypeNames: Set<String>) {
  val unknown = handWrittenTypes + dispatchableHandles + hiddenTypes - coreTypeNames
  check(unknown.isEmpty()) { "The Vulkan core has no types $unknown, for which the generator has rules" }
}

/** Fails if a hand-written class does not implement the interfaces for the chains that the registry allows. */
internal fun checkHandWrittenChains(coreStructs: List<VulkanStruct>) {
  val structNames = coreStructs.map { it.name }.toSet()
  coreStructs.filter { it.name in handWrittenTypes }.forEach { struct ->
    val extendedStructs = struct.chain?.extendedStructs.orEmpty().toSet() intersect structNames
    check(extendedStructs == handWrittenChains[struct.name].orEmpty()) {
      "The hand-written class for ${struct.name} has to extend the chains of $extendedStructs"
    }
  }
}
