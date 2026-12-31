package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A handle of Vulkan.
 *
 * @param name The name of the C type, e.g. `VkBuffer`.
 * @param objectTypeConstant The constant of `VkObjectType` for this handle, e.g. `VK_OBJECT_TYPE_BUFFER`.
 * @param isDispatchable Whether Vulkan functions are called through this handle, e.g. `VkDevice`.
 */
internal data class VulkanHandle(
  val name: String,
  val origin: VulkanOrigin,
  val objectTypeConstant: String,
  val isDispatchable: Boolean,
)

internal val VulkanHandle.wrapperName: String get() = wrapperNameOf(name) + "Handle"
