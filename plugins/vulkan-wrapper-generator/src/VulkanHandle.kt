package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A handle of the Vulkan core.
 *
 * @param name The name of the C type, e.g. `VkBuffer`.
 * @param sinceVersion The first Vulkan version with this handle, e.g. `1.1`.
 * @param objectTypeConstant The constant of `VkObjectType` for this handle, e.g. `VK_OBJECT_TYPE_BUFFER`.
 * @param isDispatchable Whether Vulkan functions are called through this handle, e.g. `VkDevice`.
 */
internal data class VulkanHandle(
  val name: String,
  val sinceVersion: String,
  val objectTypeConstant: String,
  val isDispatchable: Boolean,
)

internal val VulkanHandle.wrapperName: String get() = "Vulkan${name.removePrefix("Vk")}Handle"
