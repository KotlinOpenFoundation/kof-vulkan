@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_TAG_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsObjectTagInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanObject
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.convert

/**
 * The Vulkan struct `VkDebugUtilsObjectTagInfoEXT`: data for tools that know the [tagName].
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDebugUtilsObjectTagInfoEXT.html).
 *
 * Not a data class, whose `copy` could combine the type with the handle of another object.
 *
 * @param objectType The type of the object, which can be one that the wrapper does not have.
 * @param objectHandle The Vulkan handle as a number.
 * @param tag The data, which must not be empty.
 * @since `VK_EXT_debug_utils`
 */
class VulkanDebugUtilsObjectTagInfoEXT @VulkanNativeInterop constructor(
  val objectType: VulkanObjectType,
  @property:VulkanNativeInterop val objectHandle: ULong,
  val tagName: ULong,
  val tag: ByteArray,
) {

  constructor(vulkanObject: VulkanObject, tagName: ULong, tag: ByteArray) :
    this(vulkanObject.objectType, vulkanObject.objectHandle, tagName, tag)

  override fun equals(other: Any?): Boolean =
    other is VulkanDebugUtilsObjectTagInfoEXT &&
      objectType == other.objectType &&
      objectHandle == other.objectHandle &&
      tagName == other.tagName &&
      tag.contentEquals(other.tag)

  override fun hashCode(): Int = listOf(objectType, objectHandle, tagName, tag.contentHashCode()).hashCode()

  override fun toString(): String =
    "VulkanDebugUtilsObjectTagInfoEXT(" +
      "objectType=$objectType, objectHandle=$objectHandle, tagName=$tagName, tag=${tag.contentToString()})"
}

@VulkanModuleApi
fun VulkanDebugUtilsObjectTagInfoEXT.writeTo(native: VkDebugUtilsObjectTagInfoEXT, scratch: ScratchBuffer) {
  native.sType = VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_TAG_INFO_EXT
  native.objectType = objectType.vulkanValue
  native.objectHandle = objectHandle
  native.tagName = tagName
  native.tagSize = tag.size.convert()
  native.pTag = scratch.writeBytes(tag)
}
