@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkDebugUtilsMessengerCallbackEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_FALSE
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageSeverityFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageTypeFlagsEXT
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.pointed
import kotlinx.cinterop.staticCFunction

// only created for a failure, as kotlin-logging prints a line to the standard output when it is initialized
private val logger by lazy { KotlinLogging.logger("io.github.kotlinopenfoundation.vulkan.wrapper.debug") }

/** The C function of all messengers, whose user data is a reference to their [VulkanDebugUtilsMessengerCallbackEXT]. */
internal val messengerCallback: PFN_vkDebugUtilsMessengerCallbackEXT =
  staticCFunction { messageSeverity, messageTypes, callbackData, userData ->
    try {
      callUserCallback(
        VulkanDebugUtilsMessageSeverityFlagsEXT(messageSeverity),
        VulkanDebugUtilsMessageTypeFlagsEXT(messageTypes),
        callbackData,
        userData,
      )
    } catch (exception: Throwable) {
      logFailure(exception)
    }
    // the application does not decide whether the Vulkan function fails, which only layers are meant to do
    VK_FALSE
  }

private fun callUserCallback(
  messageSeverity: VulkanDebugUtilsMessageSeverityFlagsEXT,
  messageTypes: VulkanDebugUtilsMessageTypeFlagsEXT,
  callbackData: CPointer<VkDebugUtilsMessengerCallbackDataEXT>?,
  userData: COpaquePointer?,
) {
  val callback = checkNotNull(userData) { "Vulkan passed no user data to the callback of a messenger" }
    .asStableRef<VulkanDebugUtilsMessengerCallbackEXT>().get()
  val message = checkNotNull(callbackData) { "Vulkan passed no data to the callback of a messenger" }
  callback(messageSeverity, messageTypes, readCallbackData(message.pointed))
}

private fun logFailure(exception: Throwable) {
  try {
    logger.error(exception) { "The callback for a debug message of Vulkan failed" }
  } catch (_: Throwable) {
    // an exception, here of an appender of the application, would end the process in the C function
  }
}
