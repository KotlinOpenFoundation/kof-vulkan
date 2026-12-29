package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A struct of the Vulkan core.
 *
 * @param name The name of the C type, e.g. `VkExtent2D`.
 * @param sinceVersion The first Vulkan version with this struct, e.g. `1.1`.
 * @param isReturnedOnly Whether only Vulkan fills this struct, so that applications never pass it.
 */
internal data class VulkanStruct(
  val name: String,
  val sinceVersion: String,
  val isReturnedOnly: Boolean,
  val members: List<VulkanMember>,
)

/**
 * A member of a [VulkanStruct].
 *
 * @param typeName The name of the C type without pointers and array sizes, e.g. `VkFormat` or `uint32_t`.
 * @param isOptional Whether zero is always valid.
 * @param hasOwnRules Whether the registry leaves the validity of the member to the text of the specification.
 * @param comment The description in the registry, which most members do not have.
 */
internal data class VulkanMember(
  val name: String,
  val typeName: String,
  val isPointer: Boolean = false,
  val isArray: Boolean = false,
  val isOptional: Boolean = false,
  val hasOwnRules: Boolean = false,
  val comment: String? = null,
)

internal val VulkanStruct.wrapperName: String get() = "Vulkan" + name.removePrefix("Vk")
