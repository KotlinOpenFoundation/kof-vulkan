package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A function of the Vulkan core.
 *
 * @param name The name in the core, e.g. `vkCmdPipelineBarrier2`.
 * @param sinceVersion The first Vulkan version with this function, e.g. `1.3`.
 * @param returnType The C type of the result, e.g. `VkResult` or `void`.
 * @param variants The ways to get the function, in the order in which they are tried.
 * @param successCodes The constants of `VkResult` that are not errors, if it returns one.
 * @param errorCodes The constants of `VkResult` for errors, also those of extensions.
 * @param synchronizedObjects What other threads must not use during the call, in the words of the registry:
 * the name of a parameter, a path such as `maybe:pWrites[].dstSet`, or a text with markup for names.
 */
internal data class VulkanFunction(
  val name: String,
  val sinceVersion: String,
  val returnType: String,
  val parameters: List<VulkanMember>,
  val variants: List<VulkanFunctionVariant>,
  val successCodes: List<String> = emptyList(),
  val errorCodes: List<String> = emptyList(),
  val synchronizedObjects: List<String> = emptyList(),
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
  get() = when (parameters.first().typeName) {
    "VkInstance" -> VulkanFunctionOwner.Instance
    "VkPhysicalDevice" -> VulkanFunctionOwner.PhysicalDevice
    "VkDevice", "VkQueue", "VkCommandBuffer" -> VulkanFunctionOwner.Device
    else -> VulkanFunctionOwner.Loader
  }
