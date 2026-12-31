@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CREATE_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageSeverityFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageTypeFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessengerCreateFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.reinterpret

/**
 * Receives a message about the use of Vulkan.
 *
 * Any thread can call it, in the middle of a Vulkan function, which waits for it.
 * It must not call Vulkan functions.
 * Its exceptions are logged and do not reach the caller of the Vulkan function.
 */
typealias VulkanDebugUtilsMessengerCallbackEXT = (
  messageSeverity: VulkanDebugUtilsMessageSeverityFlagsEXT,
  messageTypes: VulkanDebugUtilsMessageTypeFlagsEXT,
  callbackData: VulkanDebugUtilsMessengerCallbackDataEXT,
) -> Unit

/**
 * The Vulkan struct `VkDebugUtilsMessengerCreateInfoEXT`.
 * See its
 * [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDebugUtilsMessengerCreateInfoEXT.html).
 *
 * In the chain of [VulkanInstanceCreateInfo] it receives the messages of `vkCreateInstance` and `vkDestroyInstance`.
 *
 * @param flags Reserved by Vulkan.
 * @param messageSeverity The severities of the messages to receive.
 * @param messageType The types of the messages to receive.
 * @param userCallback Is kept until the messenger or the instance is destroyed.
 * @since `VK_EXT_debug_utils`
 */
data class VulkanDebugUtilsMessengerCreateInfoEXT(
  val flags: VulkanDebugUtilsMessengerCreateFlagsEXT = VulkanDebugUtilsMessengerCreateFlagsEXT.None,
  val messageSeverity: VulkanDebugUtilsMessageSeverityFlagsEXT,
  val messageType: VulkanDebugUtilsMessageTypeFlagsEXT,
  val userCallback: VulkanDebugUtilsMessengerCallbackEXT,
) : VulkanInstanceCreateInfoExtension {

  @VulkanModuleApi
  override fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> =
    scratch.writeVariable<VkDebugUtilsMessengerCreateInfoEXT> { writeTo(it, scratch) }.reinterpret()
}

/** The callback is released with the resources of the [scratch] buffer, unless they are taken from it. */
@VulkanModuleApi
fun VulkanDebugUtilsMessengerCreateInfoEXT.writeTo(
  native: VkDebugUtilsMessengerCreateInfoEXT,
  scratch: ScratchBuffer,
) {
  val callbackReference = StableRef.create(userCallback)
  scratch.closeAfterCall(AutoCloseable { callbackReference.dispose() })
  native.sType = VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CREATE_INFO_EXT
  native.flags = flags.vulkanValue
  native.messageSeverity = messageSeverity.vulkanValue
  native.messageType = messageType.vulkanValue
  native.pfnUserCallback = messengerCallback
  native.pUserData = callbackReference.asCPointer()
}
