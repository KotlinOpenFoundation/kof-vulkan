package io.github.kotlinopenfoundation.vulkan.generator

// Which types are not generated

/** Structs and unions with hand-written classes. */
internal val handWrittenTypes = setOf(
  "VkClearColorValue",
  "VkClearValue",
  // Vulkan passes it to the callback, which gets objects that can be unknown to the wrapper
  "VkDebugUtilsMessengerCallbackDataEXT",
  "VkDebugUtilsObjectNameInfoEXT",
  // the callback is a Kotlin lambda
  "VkDebugUtilsMessengerCreateInfoEXT",
  // an object is passed as its type and address
  "VkDebugUtilsObjectTagInfoEXT",
  // the handles of its physical devices need an instance
  "VkPhysicalDeviceGroupProperties",
  // the size of its code is in bytes, although the code consists of larger numbers
  "VkShaderModuleCreateInfo",
  // its type determines which of its lists is used
  "VkWriteDescriptorSet",
)

/** The structs whose chain can contain a struct with a hand-written class, which has to implement their interfaces. */
internal val handWrittenChains = mapOf(
  "VkDebugUtilsMessengerCreateInfoEXT" to setOf("VkInstanceCreateInfo"),
  "VkDebugUtilsObjectNameInfoEXT" to setOf("VkPipelineShaderStageCreateInfo", "VkSamplerCreateInfo"),
  "VkShaderModuleCreateInfo" to setOf("VkPipelineShaderStageCreateInfo"),
)

/** Structs with hand-written classes that have no chain, although the registry has structs for it. */
internal val structsWithoutChain = setOf("VkDebugUtilsMessengerCallbackDataEXT")

/** Handles with hand-written classes, as Vulkan functions are called through them. */
internal val dispatchableHandles = setOf("VkInstance", "VkPhysicalDevice", "VkDevice", "VkQueue", "VkCommandBuffer")

/** Types that the wrapper does not have. */
internal val hiddenTypes = setOf(
  // the wrapper sets `sType`
  "VkStructureType",
  // function pointers are not exposed
  "PFN_vkAllocationFunction",
  "PFN_vkDebugUtilsMessengerCallbackEXT",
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

/** Fails if a type is neither generated nor in the rules, so that no type is left out unnoticed. */
internal fun checkForUnknownTypes(registry: VulkanRegistry) {
  val dispatchable = registry.handles().filter { it.isDispatchable }.map { it.name }
  val unknown = (registry.otherTypeNames() - handWrittenTypes - hiddenTypes) + (dispatchable - dispatchableHandles)
  check(unknown.isEmpty()) { "Vulkan has the types $unknown, for which the generator has no rules" }
}

/** Fails if a rule belongs to none of the [typeNames] of all features, e.g. as the type was removed. */
internal fun checkTypeRules(typeNames: Set<String>) {
  val unknown = handWrittenTypes + structsWithoutChain + dispatchableHandles + hiddenTypes - typeNames
  check(unknown.isEmpty()) { "Vulkan has no types $unknown, for which the generator has rules" }
}

/** Fails if a hand-written class does not implement the interfaces for the chains that the registry allows. */
internal fun checkHandWrittenChains(structs: List<VulkanStruct>) {
  val structNames = structs.map { it.name }.toSet()
  structs.filter { it.name in handWrittenTypes }.forEach { struct ->
    val extendedStructs = struct.chain?.extendedStructs.orEmpty().toSet() intersect structNames
    check(extendedStructs == handWrittenChains[struct.name].orEmpty()) {
      "The hand-written class for ${struct.name} has to extend the chains of $extendedStructs"
    }
  }
}
