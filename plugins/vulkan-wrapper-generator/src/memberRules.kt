package io.github.kotlinopenfoundation.vulkan.generator

// What the registry does not say about members of structs and parameters of functions,
// by "struct.member" and "function.parameter"

private const val STENCIL_LOAD_COMMENT =
  "The default `Load` is not valid for a format with stencil and the initial layout `Undefined`"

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
  "VkInputAttachmentAspectReference.inputAttachmentIndex" to "VulkanInputAttachmentIndex",
  "VkLayerProperties.specVersion" to "VulkanApiVersion",
  "VkPhysicalDeviceProperties.apiVersion" to "VulkanApiVersion",
  "VkRenderingAttachmentLocationInfo.pColorAttachmentLocations" to "VulkanColorAttachmentLocation",
  "VkRenderingInputAttachmentIndexInfo.pColorAttachmentInputIndices" to "VulkanInputAttachmentIndex",
  "VkRenderingInputAttachmentIndexInfo.pDepthInputAttachmentIndex" to "VulkanInputAttachmentIndex",
  "VkRenderingInputAttachmentIndexInfo.pStencilInputAttachmentIndex" to "VulkanInputAttachmentIndex",
  "VkSubpassDependency.srcSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency.dstSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency2.srcSubpass" to "VulkanSubpassIndex",
  "VkSubpassDependency2.dstSubpass" to "VulkanSubpassIndex",
  "VkSubpassDescription.pPreserveAttachments" to "VulkanAttachmentIndex",
  "VkSubpassDescription2.pPreserveAttachments" to "VulkanAttachmentIndex",
  "VkSwapchainCreateInfoKHR.pQueueFamilyIndices" to "VulkanQueueFamilyIndex",
  "vkGetDeviceQueue.queueFamilyIndex" to "VulkanQueueFamilyIndex",
  "vkGetPhysicalDeviceSurfaceSupportKHR.queueFamilyIndex" to "VulkanQueueFamilyIndex",
)

/** Data classes for arrays of fixed size, with a component for each element. */
internal val arrayClasses = mapOf(
  "VkDebugUtilsLabelEXT.color" to "VulkanDebugUtilsLabelColorEXT",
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
  "vkCmdSetBlendConstants.blendConstants" to "VulkanBlendConstants",
)

/** Arrays of fixed size that are read as lists, as they have too many elements for a class. */
internal val arraysReadAsLists = setOf("VkDeviceGroupPresentCapabilitiesKHR.presentMask")

/** Members for results of a hand-written function, which are no properties of the struct. */
internal val resultMembers = setOf("VkPresentInfoKHR.pResults")

/** Value classes for arrays with a UUID or LUID. */
internal val identifierClasses = mapOf(
  "VkPhysicalDeviceHostImageCopyProperties.optimalTilingLayoutUUID" to "VulkanOptimalTilingLayoutUuid",
  "VkPhysicalDeviceIDProperties.deviceUUID" to "VulkanDeviceUuid",
  "VkPhysicalDeviceIDProperties.driverUUID" to "VulkanDriverUuid",
  "VkPhysicalDeviceIDProperties.deviceLUID" to "VulkanDeviceLuid",
  "VkPhysicalDeviceProperties.pipelineCacheUUID" to "VulkanPipelineCacheUuid",
  "VkPhysicalDeviceVulkan11Properties.deviceUUID" to "VulkanDeviceUuid",
  "VkPhysicalDeviceVulkan11Properties.driverUUID" to "VulkanDriverUuid",
  "VkPhysicalDeviceVulkan11Properties.deviceLUID" to "VulkanDeviceLuid",
  "VkPhysicalDeviceVulkan14Properties.optimalTilingLayoutUUID" to "VulkanOptimalTilingLayoutUuid",
)

/** Lists whose size depends on another property: the Kotlin expression for the size, and its text for errors. */
internal val computedListSizes = mapOf(
  "VkPipelineMultisampleStateCreateInfo.pSampleMask" to
    ("(rasterizationSamples.vulkanValue.toInt() + 31) / 32" to "needs one per 32 samples of \$rasterizationSamples"),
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

/** Kotlin conditions for leaving out a list although its explicit count is not zero, if there are any. */
internal val emptyListConditions = mapOf(
  "VkFramebufferCreateInfo.pAttachments" to "VulkanFramebufferCreateFlags.Imageless in flags",
)

/** What applications have to know in addition to the comment of the registry. */
internal val additionalComments = mapOf(
  "VkAcquireNextImageInfoKHR.fence" to "Is signaled when the image can be used; it or the `semaphore` is required",
  "VkAcquireNextImageInfoKHR.semaphore" to "Is signaled when the image can be used; it or the `fence` is required",
  "VkAcquireNextImageInfoKHR.timeout" to "In nanoseconds",
  "VkAttachmentDescription.stencilLoadOp" to STENCIL_LOAD_COMMENT,
  "VkAttachmentDescription2.stencilLoadOp" to STENCIL_LOAD_COMMENT,
  "VkFramebufferCreateInfo.pAttachments" to "Can only be left out with the flag `Imageless`",
  "VkPipelineColorBlendStateCreateInfo.pAttachments" to
    "One for each color attachment, also if all of their state is dynamic, which ignores the values",
  "VkPipelineViewportStateCreateInfo.pScissors" to "Can only be left out if the scissors are a dynamic state",
  "VkPipelineViewportStateCreateInfo.pViewports" to "Can only be left out if the viewports are a dynamic state",
  "VkSemaphoreSubmitInfo.value" to "The value of a timeline semaphore; binary semaphores ignore it",
)

/** Comments instead of those of the registry, which are wrong or not understandable on their own. */
internal val replacedComments = mapOf(
  "VkSurfaceCapabilitiesKHR.currentExtent" to
    "Current size of the surface; no swapchain can be created while it is (0, 0), e.g. for a minimized window; " +
    "both are `UInt.MAX_VALUE` if the swapchain determines the size",
  "VkSurfaceFormatKHR.colorSpace" to "Color space that is supported together with the `format`",
  "VkSurfaceFormatKHR.format" to "Format that is supported together with the `colorSpace`",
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
  "VkDebugUtilsLabelEXT.color" to "VulkanDebugUtilsLabelColorEXT.Unspecified",
  "VkDescriptorImageInfo.imageLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkGraphicsPipelineCreateInfo.basePipelineIndex" to "-1",
  "VkImageCreateInfo.initialLayout" to "VK_IMAGE_LAYOUT_UNDEFINED",
  "VkImageMemoryBarrier.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier2.srcQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageMemoryBarrier2.dstQueueFamilyIndex" to "VulkanQueueFamilyIndex.Ignored",
  "VkImageToMemoryCopy.memoryImageHeight" to "0u",
  "VkImageToMemoryCopy.memoryRowLength" to "0u",
  "VkImageViewCreateInfo.components" to "VulkanComponentMapping()",
  "VkMemoryAllocateFlagsInfo.deviceMask" to "0u",
  "VkMemoryToImageCopy.memoryImageHeight" to "0u",
  "VkMemoryToImageCopy.memoryRowLength" to "0u",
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
  "VkPipelineMultisampleStateCreateInfo.minSampleShading" to "1f",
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
  "VkBufferMemoryBarrier2.srcAccessMask",
  "VkBufferMemoryBarrier2.dstAccessMask",
  "VkDeviceQueueCreateInfo.pQueuePriorities",
  "VkImageMemoryBarrier2.srcStageMask",
  "VkImageMemoryBarrier2.dstStageMask",
  "VkImageMemoryBarrier2.srcAccessMask",
  "VkImageMemoryBarrier2.dstAccessMask",
  "VkMemoryBarrier.srcAccessMask",
  "VkMemoryBarrier.dstAccessMask",
  "VkMemoryBarrier2.srcStageMask",
  "VkMemoryBarrier2.dstStageMask",
  "VkMemoryBarrier2.srcAccessMask",
  "VkMemoryBarrier2.dstAccessMask",
  "VkPipelineColorBlendAttachmentState.colorWriteMask",
  "VkSemaphoreSubmitInfo.stageMask",
  "VkSubpassDependency.srcStageMask",
  "VkSubpassDependency.dstStageMask",
  "VkSubpassDependency.srcAccessMask",
  "VkSubpassDependency.dstAccessMask",
  "VkSubpassDependency2.srcStageMask",
  "VkSubpassDependency2.dstStageMask",
  "VkSubpassDependency2.srcAccessMask",
  "VkSubpassDependency2.dstAccessMask",
  "vkCmdBindIndexBuffer.buffer",
  "vkCmdBindIndexBuffer2.buffer",
  "vkCmdPipelineBarrier.srcStageMask",
  "vkCmdPipelineBarrier.dstStageMask",
  "vkCmdResetEvent.stageMask",
  "vkCmdResetEvent2.stageMask",
  "vkCmdSetCullMode.cullMode",
  "vkCmdSetEvent.stageMask",
  "vkCmdWaitEvents.srcStageMask",
  "vkCmdWaitEvents.dstStageMask",
  "vkCmdWriteTimestamp2.stage",
  "vkGetPhysicalDeviceSurfaceFormatsKHR.surface",
  "vkGetPhysicalDeviceSurfacePresentModesKHR.surface",
)

/** Handles that have to be null in some cases, although the registry does not mark them as optional. */
internal val nullableHandles = setOf(
  "VkBindImageMemoryInfo.memory",
  "VkDescriptorImageInfo.sampler",
  "VkDescriptorImageInfo.imageView",
  "VkDescriptorUpdateTemplateCreateInfo.descriptorSetLayout",
  "VkDescriptorUpdateTemplateCreateInfo.pipelineLayout",
  "vkFreeCommandBuffers.pCommandBuffers",
  "vkFreeDescriptorSets.pDescriptorSets",
)

/** Handles that must not be null, although the registry leaves this to the text of the specification. */
internal val requiredHandles = setOf(
  "VkDescriptorSetLayoutBinding.pImmutableSamplers",
  "VkFramebufferCreateInfo.pAttachments",
)

/** Members with the index of a queue family, a subpass or an attachment, but not their number. */
private val indexMember = Regex(".*(QueueFamily|Attachment)\\w*Ind(ex|ices)|.*Subpass", RegexOption.IGNORE_CASE)

/** Returns the members of the [structs] and the parameters of the [functions] by the names that the rules use. */
internal fun membersByKey(structs: List<VulkanStruct>, functions: List<VulkanFunction>): Map<String, VulkanMember> {
  val structMembers = structs.flatMap { struct -> struct.members.map { "${struct.name}.${it.name}" to it } }
  val parameters = functions.flatMap { function -> function.parameters.map { "${function.name}.${it.name}" to it } }
  return (structMembers + parameters).toMap()
}

/** Fails if an index would silently become a plain number. */
internal fun checkIndexMembers(membersByKey: Map<String, VulkanMember>) {
  val indices = membersByKey.filterValues { it.typeName == "uint32_t" && indexMember.matches(it.name) }.keys
  val unknown = indices - numberClasses.keys
  check(unknown.isEmpty()) { "The rules of the generator have no Kotlin type for the indices $unknown" }
}

/** Fails if a rule belongs to no member or parameter, e.g. because of a typo. */
internal fun checkMemberRules(membersByKey: Map<String, VulkanMember>) {
  val rules = numberClasses.keys + arrayClasses.keys + arraysReadAsLists + resultMembers + identifierClasses.keys +
    computedListSizes.keys + explicitCounts + emptyListConditions.keys + additionalComments.keys +
    replacedComments.keys + additionalDefaults.keys + requiredMembers + nullableHandles + requiredHandles
  val unknown = rules - membersByKey.keys
  check(unknown.isEmpty()) { "The Vulkan registry has no members $unknown, for which the generator has rules" }
}
