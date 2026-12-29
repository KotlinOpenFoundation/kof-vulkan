package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A struct of the Vulkan core.
 *
 * @param name The name of the C type, e.g. `VkExtent2D`.
 * @param sinceVersion The first Vulkan version with this struct, e.g. `1.1`.
 * @param isReturnedOnly Whether only Vulkan fills this struct, so that applications never pass values in it.
 * @param members The members except those of the [chain].
 * @param chain The properties of a struct that starts with `sType` and `pNext`, or `null` for other structs.
 */
internal data class VulkanStruct(
  val name: String,
  val sinceVersion: String,
  val isReturnedOnly: Boolean,
  val members: List<VulkanMember>,
  val chain: VulkanChain? = null,
)

/**
 * What the registry says about the chain of a [VulkanStruct].
 *
 * @param structureType The C constant for `sType`.
 * @param isFilledByVulkan Whether Vulkan can write to the struct and its chain.
 * @param isExtensible Whether there are structs for its chain, also if only extensions have them.
 * @param extendedStructs The names of the structs that can have this one in their chain.
 */
internal data class VulkanChain(
  val structureType: String,
  val isFilledByVulkan: Boolean = false,
  val isExtensible: Boolean = false,
  val extendedStructs: List<String> = emptyList(),
)

/**
 * A member of a [VulkanStruct].
 *
 * @param typeName The name of the C type without pointers and array sizes, e.g. `VkFormat` or `uint32_t`.
 * @param arraySize The size of an array, which is a number or a C constant, or `null` for other members.
 * @param length What determines the number of elements behind a pointer or in an array, or `null` for a single one:
 * the name of another member, `null-terminated` or a formula.
 * @param isWrittenByVulkan Whether it points to memory that Vulkan writes to.
 * @param isOptional Whether zero is always valid, for a pointer to several elements that of the pointer itself.
 * @param areElementsOptional Whether zero is always valid for the elements behind a pointer.
 * @param hasOwnRules Whether the registry leaves the validity of the member to the text of the specification.
 * @param comment The description in the registry, which most members do not have.
 */
internal data class VulkanMember(
  val name: String,
  val typeName: String,
  val isPointer: Boolean = false,
  val arraySize: String? = null,
  val length: String? = null,
  val isWrittenByVulkan: Boolean = false,
  val isOptional: Boolean = false,
  val areElementsOptional: Boolean = false,
  val hasOwnRules: Boolean = false,
  val comment: String? = null,
)

internal val VulkanStruct.wrapperName: String get() = "Vulkan" + name.removePrefix("Vk")
