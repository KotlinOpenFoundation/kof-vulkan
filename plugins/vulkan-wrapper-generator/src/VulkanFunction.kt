package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A function of the Vulkan core.
 *
 * @param name The name in the core, e.g. `vkCmdPipelineBarrier2`.
 * @param firstParameterType The C type of the first parameter, e.g. `VkCommandBuffer`.
 * @param variants The ways to get the function, in the order in which they are tried.
 */
internal data class VulkanFunction(
  val name: String,
  val firstParameterType: String,
  val variants: List<VulkanFunctionVariant>,
)

/**
 * A way to get a function: by its own name, or by that of an alias from an extension.
 *
 * @param requirements The Vulkan versions and extensions that are needed together,
 * e.g. `VK_VERSION_1_3` or `VK_KHR_synchronization2`.
 */
internal data class VulkanFunctionVariant(val name: String, val requirements: Set<String>)

/**
 * What a function is loaded for, which determines the versions and extensions that count.
 *
 * @param cType The C type of the handle, or `null` for functions that are called before there is an instance.
 */
internal enum class VulkanFunctionOwner(val tableName: String, val cType: String?) {
  Loader("VulkanGlobalFunctions", null),
  Instance("VulkanInstanceFunctions", "VkInstance"),
  PhysicalDevice("VulkanPhysicalDeviceFunctions", "VkPhysicalDevice"),
  Device("VulkanDeviceFunctions", "VkDevice"),
}

internal val VulkanFunction.owner: VulkanFunctionOwner
  get() = when (firstParameterType) {
    "VkInstance" -> VulkanFunctionOwner.Instance
    "VkPhysicalDevice" -> VulkanFunctionOwner.PhysicalDevice
    "VkDevice", "VkQueue", "VkCommandBuffer" -> VulkanFunctionOwner.Device
    else -> VulkanFunctionOwner.Loader
  }
