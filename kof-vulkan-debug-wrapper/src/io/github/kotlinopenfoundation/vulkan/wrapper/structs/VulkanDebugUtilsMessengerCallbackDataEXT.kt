@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CALLBACK_DATA_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsLabelEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsObjectNameInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessengerCallbackDataFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.readList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeString
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.toKString

/**
 * The Vulkan struct `VkDebugUtilsMessengerCallbackDataEXT`: a message about the use of Vulkan.
 * See its
 * [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDebugUtilsMessengerCallbackDataEXT.html).
 *
 * Structs that a layer adds to its chain are ignored.
 *
 * @param flags Reserved by Vulkan.
 * @param messageIdName The kind of the message, e.g. the name of the rule that was violated.
 * @param messageIdNumber The number of the kind of the message.
 * @param queueLabels The active labels of the queue, usually beginning with the latest one.
 * @param cmdBufLabels The active labels of the command buffer, usually beginning with the latest one.
 * @param objects What the message is about; the first object is the most important one.
 * @since `VK_EXT_debug_utils`
 */
data class VulkanDebugUtilsMessengerCallbackDataEXT(
  val flags: VulkanDebugUtilsMessengerCallbackDataFlagsEXT = VulkanDebugUtilsMessengerCallbackDataFlagsEXT.None,
  val messageIdName: String? = null,
  val messageIdNumber: Int,
  val message: String? = null,
  val queueLabels: List<VulkanDebugUtilsLabelEXT> = emptyList(),
  val cmdBufLabels: List<VulkanDebugUtilsLabelEXT> = emptyList(),
  val objects: List<VulkanDebugUtilsObjectNameInfoEXT> = emptyList(),
)

@VulkanModuleApi
fun VulkanDebugUtilsMessengerCallbackDataEXT.writeTo(
  native: VkDebugUtilsMessengerCallbackDataEXT,
  scratch: ScratchBuffer,
) {
  // read once, as another thread could change the lists
  val queueLabelCount = queueLabels.size
  val cmdBufLabelCount = cmdBufLabels.size
  val objectCount = objects.size

  native.sType = VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CALLBACK_DATA_EXT
  native.flags = flags.vulkanValue
  native.pMessageIdName = messageIdName?.let(scratch::writeString)
  native.messageIdNumber = messageIdNumber
  native.pMessage = message?.let(scratch::writeString)
  native.queueLabelCount = queueLabelCount.toUInt()
  native.pQueueLabels = scratch.writeList(queueLabels, queueLabelCount) { value, label: VkDebugUtilsLabelEXT ->
    value.writeTo(label, scratch)
  }
  native.cmdBufLabelCount = cmdBufLabelCount.toUInt()
  native.pCmdBufLabels = scratch.writeList(cmdBufLabels, cmdBufLabelCount) { value, label: VkDebugUtilsLabelEXT ->
    value.writeTo(label, scratch)
  }
  native.objectCount = objectCount.toUInt()
  native.pObjects = scratch.writeList(objects, objectCount) { value, info: VkDebugUtilsObjectNameInfoEXT ->
    value.writeTo(info, scratch)
  }
}

internal fun readCallbackData(native: VkDebugUtilsMessengerCallbackDataEXT) =
  VulkanDebugUtilsMessengerCallbackDataEXT(
    flags = VulkanDebugUtilsMessengerCallbackDataFlagsEXT(native.flags),
    messageIdName = native.pMessageIdName?.toKString(),
    messageIdNumber = native.messageIdNumber,
    message = native.pMessage?.toKString(),
    queueLabels = native.pQueueLabels.readList(native.queueLabelCount) { labels, index -> readLabel(labels[index]) },
    cmdBufLabels = native.pCmdBufLabels.readList(native.cmdBufLabelCount) { labels, index -> readLabel(labels[index]) },
    objects = native.pObjects.readList(native.objectCount) { infos, index -> readObjectNameInfo(infos[index]) },
  )

private fun readLabel(native: VkDebugUtilsLabelEXT) = VulkanDebugUtilsLabelEXT(
  labelName = native.pLabelName?.toKString().orEmpty(),
  color = VulkanDebugUtilsLabelColorEXT(native.color[0], native.color[1], native.color[2], native.color[3]),
)
