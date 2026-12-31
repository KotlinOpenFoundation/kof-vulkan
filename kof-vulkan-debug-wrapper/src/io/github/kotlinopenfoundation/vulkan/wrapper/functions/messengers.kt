@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerEXTVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDebugUtilsMessengerEXTHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceResources
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkCreateDebugUtilsMessengerEXT`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCreateDebugUtilsMessengerEXT.html).
 *
 * The callback in [createInfo] is kept until the messenger or the [instance] is destroyed.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory]
 * @since `VK_EXT_debug_utils`
 */
fun vkCreateDebugUtilsMessengerEXT(
  instance: VulkanInstanceHandle,
  createInfo: VulkanDebugUtilsMessengerCreateInfoEXT,
): VulkanDebugUtilsMessengerEXTHandle {
  val functions = instance.functionsOf(VulkanDebugInstanceFunctions)
  val function = functions.vkCreateDebugUtilsMessengerEXT
    ?: functions.source.notAvailable("vkCreateDebugUtilsMessengerEXT")
  return withScratchBuffer { scratch ->
    val resourceCount = scratch.resourceCount
    val nativeCreateInfo =
      scratch.writeVariable<VkDebugUtilsMessengerCreateInfoEXT> { createInfo.writeTo(it, scratch) }
    val nativeMessenger = scratch.alloc<VkDebugUtilsMessengerEXTVar>()
    checkResult(
      "vkCreateDebugUtilsMessengerEXT",
      function(instance.nativePointer, nativeCreateInfo, null, nativeMessenger.ptr),
    )
    val messenger = VulkanDebugUtilsMessengerEXTHandle(
      checkNotNull(nativeMessenger.value) { "vkCreateDebugUtilsMessengerEXT returned no messenger" },
    )
    VulkanInstanceResources.add(instance, messenger, scratch.takeResources(resourceCount))
    messenger
  }
}

/**
 * The Vulkan function `vkDestroyDebugUtilsMessengerEXT`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkDestroyDebugUtilsMessengerEXT.html).
 *
 * Other threads must not use at the same time:
 * - `messenger`
 * - `instance` and all objects created from it, as their functions could call the callback
 *
 * @since `VK_EXT_debug_utils`
 */
fun vkDestroyDebugUtilsMessengerEXT(
  instance: VulkanInstanceHandle,
  messenger: VulkanDebugUtilsMessengerEXTHandle?,
) {
  val functions = instance.functionsOf(VulkanDebugInstanceFunctions)
  val function = functions.vkDestroyDebugUtilsMessengerEXT
    ?: functions.source.notAvailable("vkDestroyDebugUtilsMessengerEXT")
  val resources = messenger?.let { VulkanInstanceResources.remove(instance, it) }.orEmpty()
  function(instance.nativePointer, messenger?.nativePointer, null)
  resources.forEach { it.close() }
}
