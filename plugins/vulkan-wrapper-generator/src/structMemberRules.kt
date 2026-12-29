package io.github.kotlinopenfoundation.vulkan.generator

// What the registry does not say about members of structs, by "struct.member"

/** Structs whose members look regular, but another member determines which of their lists is used. */
internal val irregularStructs = setOf("VkWriteDescriptorSet")

/** Unions with hand-written sealed interfaces. */
internal val handWrittenUnions = setOf("VkClearColorValue", "VkClearValue")

/** Numbers with an own Kotlin type, e.g. as they have special values such as `VK_ATTACHMENT_UNUSED`. */
internal val numberClasses = mapOf(
  "VkApplicationInfo.apiVersion" to "VulkanApiVersion",
  "VkAttachmentReference.attachment" to "VulkanAttachmentIndex",
  "VkAttachmentReference2.attachment" to "VulkanAttachmentIndex",
  "VkBufferCreateInfo.pQueueFamilyIndices" to "VulkanQueueFamilyIndex",
  "VkBufferMemoryBarrier.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkBufferMemoryBarrier.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkBufferMemoryBarrier2.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkBufferMemoryBarrier2.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkClearAttachment.colorAttachment" to "VulkanAttachmentIndex",
  "VkCommandBufferInheritanceInfo.subpass" to "VulkanSubpassIndex",
  "VkCommandPoolCreateInfo.queueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkDeviceQueueCreateInfo.queueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkDeviceQueueInfo2.queueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkGraphicsPipelineCreateInfo.subpass" to "VulkanSubpassIndex",
  "VkImageCreateInfo.pQueueFamilyIndices" to "VulkanQueueFamilyIndex",
  "VkImageMemoryBarrier.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkImageMemoryBarrier.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkImageMemoryBarrier2.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkImageMemoryBarrier2.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex",
  "VkInputAttachmentAspectReference.subpass" to "VulkanSubpassIndex",
  "VkPhysicalDeviceProperties.apiVersion" to "VulkanApiVersion",
  "VkSubpassDependency.srcSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency.dstSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency2.srcSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency2.dstSubpass" to "VulkanSubpassIndex",
  "VkSubpassDescription.pPreserveAttachments" to "VulkanAttachmentIndex",
  "VkSubpassDescription2.pPreserveAttachments" to "VulkanAttachmentIndex",
)

/** Data classes for arrays of fixed size, with a component for each element. */
internal val arrayClasses = mapOf(
  "VkImageBlit.srcOffsets" to "VulkanBlitOffsets",
  "VkImageBlit.dstOffsets" to "VulkanBlitOffsets",
  "VkImageBlit2.srcOffsets" to "VulkanBlitOffsets",
  "VkImageBlit2.dstOffsets" to "VulkanBlitOffsets",
  "VkPhysicalDeviceLimits.lineWidthRange" to "VulkanFloatRange",
  "VkPhysicalDeviceLimits.maxComputeWorkGroupCount" to "VulkanWorkGroupDimensions",
  "VkPhysicalDeviceLimits.maxComputeWorkGroupSize" to "VulkanWorkGroupDimensions",
  "VkPhysicalDeviceLimits.maxViewportDimensions" to "VulkanExtent2D",
  "VkPhysicalDeviceLimits.pointSizeRange" to "VulkanFloatRange",
  "VkPhysicalDeviceLimits.viewportBoundsRange" to "VulkanFloatRange",
  "VkPipelineColorBlendStateCreateInfo.blendConstants" to "VulkanBlendConstants",
)

/** Value classes for arrays with a UUID or LUID. */
internal val identifierClasses = mapOf(
  "VkPhysicalDeviceIDProperties.deviceUUID" to "VulkanDeviceUuid",
  "VkPhysicalDeviceIDProperties.driverUUID" to "VulkanDriverUuid",
  "VkPhysicalDeviceIDProperties.deviceLUID" to "VulkanDeviceLuid",
  "VkPhysicalDeviceProperties.pipelineCacheUUID" to "VulkanPipelineCacheUuid",
  "VkPhysicalDeviceVulkan11Properties.deviceUUID" to "VulkanDeviceUuid",
  "VkPhysicalDeviceVulkan11Properties.driverUUID" to "VulkanDriverUuid",
  "VkPhysicalDeviceVulkan11Properties.deviceLUID" to "VulkanDeviceLuid",
)

/** Sizes of lists that also matter if the list is empty, so that they are properties without a default value. */
internal val explicitCounts = setOf(
  "VkDescriptorSetLayoutBinding.descriptorCount",
  "VkFramebufferCreateInfo.attachmentCount",
  "VkPipelineViewportStateCreateInfo.scissorCount",
  "VkPipelineViewportStateCreateInfo.viewportCount",
  "VkRenderingAttachmentLocationInfo.colorAttachmentCount",
  "VkRenderingInputAttachmentIndexInfo.colorAttachmentCount",
)

/** Default values that turn something off or leave it unused: a Kotlin expression, or the C constant of an enum. */
internal val additionalDefaults = mapOf(
  "VkApplicationInfo.applicationVersion" to "0u",
  "VkApplicationInfo.engineVersion" to "0u",
  "VkAttachmentDescription.stencilLoadOp" to "VK_ATTACHMENT_LOAD_OP_LOAD",
  "VkAttachmentDescription.stencilStoreOp" to "VK_ATTACHMENT_STORE_OP_STORE",
  "VkAttachmentDescription2.stencilLoadOp" to "VK_ATTACHMENT_LOAD_OP_LOAD",
  "VkAttachmentDescription2.stencilStoreOp" to "VK_ATTACHMENT_STORE_OP_STORE",
  "VkAttachmentReference2.aspectMask" to "VulkanImageAspectFlags.None",
  "VkBufferImageCopy.bufferRowLength" to "0u",
  "VkBufferImageCopy.bufferImageHeight" to "0u",
  "VkBufferImageCopy2.bufferRowLength" to "0u",
  "VkBufferImageCopy2.bufferImageHeight" to "0u",
  "VkBufferMemoryBarrier.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkBufferMemoryBarrier.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkBufferMemoryBarrier2.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkBufferMemoryBarrier2.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkCommandBufferInheritanceRenderingInfo.depthAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkCommandBufferInheritanceRenderingInfo.stencilAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkCommandBufferInheritanceRenderingInfo.viewMask" to "0u",
  "VkCommandBufferSubmitInfo.deviceMask" to "0u",
  "VkComponentMapping.r" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.g" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.b" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComponentMapping.a" to "VK_COMPONENT_SWIZZLE_IDENTITY",
  "VkComputePipelineCreateInfo.basePipelineIndex" to "-1",
  "VkDescriptorImageInfo.imageLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkGraphicsPipelineCreateInfo.basePipelineIndex" to "-1",
  "VkImageCreateInfo.initialLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkImageMemoryBarrier.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier2.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier2.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageViewCreateInfo.components" to "VulkanComponentMapping()",
  "VkMemoryAllocateFlagsInfo.deviceMask" to "0u",
  "VkPipelineColorBlendAttachmentState.srcColorBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.dstColorBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.colorBlendOp" to "VK_BLEND_OP_ADD",
  "VkPipelineColorBlendAttachmentState.srcAlphaBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.dstAlphaBlendFactor" to "VK_BLEND_FACTOR_ZERO",
  "VkPipelineColorBlendAttachmentState.alphaBlendOp" to "VK_BLEND_OP_ADD",
  "VkPipelineColorBlendStateCreateInfo.blendConstants" to "VulkanBlendConstants(0f, 0f, 0f, 0f)",
  "VkPipelineColorBlendStateCreateInfo.logicOp" to "VK_LOGIC_OP_COPY",
  "VkPipelineDepthStencilStateCreateInfo.maxDepthBounds" to "1f",
  "VkPipelineDepthStencilStateCreateInfo.minDepthBounds" to "0f",
  "VkPipelineRasterizationStateCreateInfo.depthBiasClamp" to "0f",
  "VkPipelineRasterizationStateCreateInfo.depthBiasConstantFactor" to "0f",
  "VkPipelineRasterizationStateCreateInfo.depthBiasSlopeFactor" to "0f",
  "VkPipelineRasterizationStateCreateInfo.lineWidth" to "1f",
  "VkPipelineRenderingCreateInfo.depthAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkPipelineRenderingCreateInfo.stencilAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkPipelineRenderingCreateInfo.viewMask" to "0u",
  "VkRenderingAreaInfo.depthAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkRenderingAreaInfo.stencilAttachmentFormat" to "VK_FORMAT_UNDEFINED",
  "VkRenderingAreaInfo.viewMask" to "0u",
  "VkRenderingAttachmentInfo.resolveImageLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkRenderingInfo.viewMask" to "0u",
  "VkSamplerCreateInfo.borderColor" to "VK_BORDER_COLOR_FLOAT_TRANSPARENT_BLACK",
  "VkSamplerCreateInfo.compareOp" to "VK_COMPARE_OP_NEVER",
  "VkSamplerCreateInfo.maxAnisotropy" to "1f",
  "VkSamplerCreateInfo.minLod" to "0f",
  "VkSamplerCreateInfo.mipLodBias" to "0f",
  "VkSamplerYcbcrConversionCreateInfo.components" to "VulkanComponentMapping()",
  "VkSemaphoreSubmitInfo.deviceIndex" to "0u",
  "VkSemaphoreSubmitInfo.value" to "0u",
  "VkStencilOpState.failOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.passOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.depthFailOp" to "VK_STENCIL_OP_KEEP",
  "VkStencilOpState.reference" to "0u",
  "VkSubpassDependency2.viewOffset" to "0",
  "VkSubpassDescription2.viewMask" to "0u",
)

/** Members without a default value although zero is allowed, as it silently has no effect or is rarely valid. */
internal val requiredMembers = setOf(
  "VkBindImageMemoryInfo.memory",
  "VkBufferMemoryBarrier2.srcStageMask",
  "VkBufferMemoryBarrier2.dstStageMask",
  "VkDeviceQueueCreateInfo.pQueuePriorities",
  "VkImageMemoryBarrier2.srcStageMask",
  "VkImageMemoryBarrier2.dstStageMask",
  "VkMemoryBarrier2.srcStageMask",
  "VkMemoryBarrier2.dstStageMask",
  "VkPipelineColorBlendAttachmentState.colorWriteMask",
  "VkSemaphoreSubmitInfo.stageMask",
  "VkSubpassDependency.srcStageMask",
  "VkSubpassDependency.dstStageMask",
  "VkSubpassDependency2.srcStageMask",
  "VkSubpassDependency2.dstStageMask",
)

/** Handles that have to be null in some cases, although the registry does not mark them as optional. */
internal val nullableHandles = setOf(
  "VkBindImageMemoryInfo.memory",
  "VkDescriptorImageInfo.sampler",
  "VkDescriptorImageInfo.imageView",
  "VkDescriptorUpdateTemplateCreateInfo.descriptorSetLayout",
  "VkDescriptorUpdateTemplateCreateInfo.pipelineLayout",
)

/** Fails if a rule belongs to no member of the [structs], e.g. because of a typo. */
internal fun checkStructMemberRules(structs: List<VulkanStruct>) {
  val members = structs.flatMap { struct -> struct.members.map { "${struct.name}.${it.name}" } }.toSet()
  val rules = numberClasses.keys + arrayClasses.keys + identifierClasses.keys + explicitCounts +
    additionalDefaults.keys + requiredMembers + nullableHandles
  val unknown = rules - members
  check(unknown.isEmpty()) { "The Vulkan registry has no struct members $unknown, for which the generator has rules" }
}
