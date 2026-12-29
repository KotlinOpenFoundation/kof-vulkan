package io.github.kotlinopenfoundation.vulkan.generator

// What the registry does not say about members of structs, by "struct.member"

/** Unions with hand-written sealed interfaces. */
internal val handWrittenUnions = setOf("VkClearColorValue", "VkClearValue")

/** Numbers with an own Kotlin type, e.g. as they have special values such as `VK_ATTACHMENT_UNUSED`. */
internal val numberClasses = mapOf(
  "VkAttachmentReference.attachment" to "VulkanAttachmentIndex",
  "VkClearAttachment.colorAttachment" to "VulkanAttachmentIndex",
  "VkInputAttachmentAspectReference.subpass" to "VulkanSubpassIndex",
  "VkPhysicalDeviceProperties.apiVersion" to "VulkanApiVersion",
  "VkSubpassDependency.srcSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency.dstSubpass" to "VulkanSubpassIndex",
  "VkSubpassDescription.pPreserveAttachments" to "VulkanAttachmentIndex",
)

/** Data classes for arrays of fixed size, with a component for each element. */
internal val arrayClasses = mapOf(
  "VkImageBlit.srcOffsets" to "VulkanBlitOffsets",
  "VkImageBlit.dstOffsets" to "VulkanBlitOffsets",
  "VkPhysicalDeviceLimits.lineWidthRange" to "VulkanFloatRange",
  "VkPhysicalDeviceLimits.maxComputeWorkGroupCount" to "VulkanWorkGroupDimensions",
  "VkPhysicalDeviceLimits.maxComputeWorkGroupSize" to "VulkanWorkGroupDimensions",
  "VkPhysicalDeviceLimits.maxViewportDimensions" to "VulkanExtent2D",
  "VkPhysicalDeviceLimits.pointSizeRange" to "VulkanFloatRange",
  "VkPhysicalDeviceLimits.viewportBoundsRange" to "VulkanFloatRange",
)

/** Value classes for arrays with a UUID. */
internal val uuidClasses = mapOf(
  "VkPhysicalDeviceProperties.pipelineCacheUUID" to "VulkanPipelineCacheUuid",
)

/** Sizes of lists that also matter if the list is empty, so that they are properties. */
internal val explicitCounts = setOf(
  "VkDescriptorSetLayoutBinding.descriptorCount",
)

/** Default values that turn something off or leave it unused: a number or the name of a C constant. */
internal val additionalDefaults = mapOf(
  "VkAttachmentDescription.stencilLoadOp" to "VK_ATTACHMENT_LOAD_OP_LOAD",
  "VkAttachmentDescription.stencilStoreOp" to "VK_ATTACHMENT_STORE_OP_STORE",
  "VkBufferImageCopy.bufferRowLength" to "0u",
  "VkBufferImageCopy.bufferImageHeight" to "0u",
  "VkComponentMapping.r" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.g" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.b" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.a" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkDescriptorImageInfo.imageLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkPipelineColorBlendAttachmentState.srcColorBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.dstColorBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.colorBlendOp" to "VK_BLEND_OP_ADD",
  "VkPipelineColorBlendAttachmentState.srcAlphaBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.dstAlphaBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.alphaBlendOp" to "VK_BLEND_OP_ADD",
  "VkStencilOpState.failOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.passOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.depthFailOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.reference" to "0u",
)

/** Optional members without a default value, as nothing is drawn, bound or synchronized without them. */
internal val requiredMembers = setOf(
  "VkDescriptorSetLayoutBinding.descriptorCount",
  "VkPipelineColorBlendAttachmentState.colorWriteMask",
  "VkSubpassDependency.srcStageMask",
  "VkSubpassDependency.dstStageMask",
)

/** Handles that have to be null in some cases, although the registry does not mark them as optional. */
internal val nullableHandles = setOf(
  "VkDescriptorImageInfo.sampler",
  "VkDescriptorImageInfo.imageView",
)

/** Fails if a rule belongs to no member of the [structs], e.g. because of a typo. */
internal fun checkStructMemberRules(structs: List<VulkanStruct>) {
  val members = structs.flatMap { struct -> struct.members.map { "${struct.name}.${it.name}" } }.toSet()
  val rules = numberClasses.keys + arrayClasses.keys + uuidClasses.keys + explicitCounts +
    additionalDefaults.keys + requiredMembers + nullableHandles
  val unknown = rules - members
  check(unknown.isEmpty()) { "The Vulkan registry has no struct members $unknown, for which the generator has rules" }
}
