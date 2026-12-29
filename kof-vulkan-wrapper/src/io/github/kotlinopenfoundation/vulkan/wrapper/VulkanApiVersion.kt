package io.github.kotlinopenfoundation.vulkan.wrapper

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_0
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_1
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_2
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_3
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_API_VERSION_1_4
import kotlinx.cinterop.ExperimentalForeignApi

private const val VARIANT_SHIFT = 29
private const val MAJOR_SHIFT = 22
private const val MINOR_SHIFT = 12

private const val MAX_VARIANT = 0x7u
private const val MAX_MAJOR = 0x7Fu
private const val MAX_MINOR = 0x3FFu
private const val MAX_PATCH = 0xFFFu

/**
 * A version of the Vulkan API, not of an application or driver.
 *
 * @param vulkanValue The number in the C structs, as calculated by `VK_MAKE_API_VERSION`.
 */
@OptIn(ExperimentalForeignApi::class)
inline value class VulkanApiVersion(val vulkanValue: UInt) : Comparable<VulkanApiVersion> {

  /** Zero for Vulkan; other APIs based on it, such as Vulkan SC, have other variants. */
  val variant: UInt get() = vulkanValue shr VARIANT_SHIFT

  val major: UInt get() = (vulkanValue shr MAJOR_SHIFT) and MAX_MAJOR

  val minor: UInt get() = (vulkanValue shr MINOR_SHIFT) and MAX_MINOR

  val patch: UInt get() = vulkanValue and MAX_PATCH

  /** Compares versions of the same [variant]. */
  override fun compareTo(other: VulkanApiVersion): Int = vulkanValue.compareTo(other.vulkanValue)

  override fun toString(): String {
    val version = "$major.$minor.$patch"
    return if (variant == 0u) version else "$version (variant $variant)"
  }

  companion object {

    val V1_0: VulkanApiVersion get() = VulkanApiVersion(VK_API_VERSION_1_0)
    val V1_1: VulkanApiVersion get() = VulkanApiVersion(VK_API_VERSION_1_1)
    val V1_2: VulkanApiVersion get() = VulkanApiVersion(VK_API_VERSION_1_2)
    val V1_3: VulkanApiVersion get() = VulkanApiVersion(VK_API_VERSION_1_3)
    val V1_4: VulkanApiVersion get() = VulkanApiVersion(VK_API_VERSION_1_4)

    fun of(major: UInt, minor: UInt, patch: UInt = 0u, variant: UInt = 0u): VulkanApiVersion {
      require(major <= MAX_MAJOR && minor <= MAX_MINOR && patch <= MAX_PATCH && variant <= MAX_VARIANT) {
        "The Vulkan version $major.$minor.$patch with variant $variant has a number that is too large"
      }
      return VulkanApiVersion(
        (variant shl VARIANT_SHIFT) or (major shl MAJOR_SHIFT) or (minor shl MINOR_SHIFT) or patch,
      )
    }
  }
}
