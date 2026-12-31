@file:OptIn(ExperimentalAtomicApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageSeverityFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageTypeFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCreateInfoEXT
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update

/** Collects the warnings and errors of the validation layers. */
class ValidationMessages {

  // Vulkan can call the callback from several threads
  private val received = AtomicReference(emptyList<String>())

  val createInfo = VulkanDebugUtilsMessengerCreateInfoEXT(
    messageSeverity = VulkanDebugUtilsMessageSeverityFlagsEXT.Warning + VulkanDebugUtilsMessageSeverityFlagsEXT.Error,
    messageType = VulkanDebugUtilsMessageTypeFlagsEXT.Validation,
    userCallback = { severity, _, data ->
      received.update { it + "$severity ${data.messageIdName}: ${data.message} ${data.objects}" }
    },
  )

  /** Returns the messages since the last call. */
  fun take(): List<String> = received.exchange(emptyList())
}
