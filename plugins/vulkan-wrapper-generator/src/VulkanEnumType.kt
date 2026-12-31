package io.github.kotlinopenfoundation.vulkan.generator

/** A type of the Vulkan core whose values are named constants. */
internal sealed interface VulkanEnumType {

  /** The name of the C type, e.g. `VkImageLayout`. */
  val name: String

  /** The first Vulkan version with this type, e.g. `1.1`. */
  val sinceVersion: String

  /** The constants of all core versions, without aliases. */
  val constants: List<VulkanConstant>
}

/**
 * A type with one of several values.
 *
 * @param isSigned Whether a constant is negative: the C bindings use `Int` for these enums and `UInt` for the others.
 */
internal data class VulkanEnum(
  override val name: String,
  override val sinceVersion: String,
  override val constants: List<VulkanConstant>,
  val isSigned: Boolean,
) : VulkanEnumType

/**
 * A type with any combination of flags, e.g. `VkBufferUsageFlags`.
 *
 * It includes the constants of its `FlagBits` type, and has none if its flags are reserved or only used by extensions.
 *
 * @param bitsName The name of the type for a single flag, e.g. `VkBufferUsageFlagBits`, or `null` for reserved flags.
 */
internal data class VulkanFlags(
  override val name: String,
  override val sinceVersion: String,
  override val constants: List<VulkanConstant>,
  val is64Bit: Boolean,
  val bitsName: String?,
) : VulkanEnumType

/**
 * A constant of a [VulkanEnumType].
 *
 * @param name The name of the C constant, e.g. `VK_IMAGE_LAYOUT_GENERAL`.
 * @param sinceVersion The first Vulkan version with this constant, e.g. `1.1`.
 * For a constant of an extension it is the version of its type.
 * @param comment The description in the registry, which most constants do not have.
 * @param extension The extension with this constant, or `null` for a constant of the core.
 */
internal data class VulkanConstant(
  val name: String,
  val sinceVersion: String,
  val comment: String?,
  val extension: String? = null,
)

internal val VulkanEnumType.wrapperName: String get() = "Vulkan" + name.removePrefix("Vk")
