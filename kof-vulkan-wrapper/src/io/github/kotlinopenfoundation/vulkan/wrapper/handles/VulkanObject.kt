package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType

/**
 * A handle of any Vulkan object, for functions that accept all types of objects.
 *
 * The type is part of the handle, so it cannot contradict the object.
 * Only the wrapper implements this interface.
 */
@SubclassOptInRequired(VulkanModuleApi::class)
interface VulkanObject {

  /** The constant for the type, e.g. `VulkanObjectType.Buffer`. */
  val objectType: VulkanObjectType

  /** The Vulkan handle as a number, as in the C struct `VkDebugUtilsObjectNameInfoEXT`. */
  @VulkanNativeInterop
  val objectHandle: ULong
}
