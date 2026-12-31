@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_NAME_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsObjectNameInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanObject
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeString
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString

/**
 * The Vulkan struct `VkDebugUtilsObjectNameInfoEXT`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDebugUtilsObjectNameInfoEXT.html).
 *
 * Not a data class, whose `copy` could combine the type with the handle of another object.
 *
 * @param objectType The type of the object, which can be one that the wrapper does not have.
 * @param objectHandle The Vulkan handle as a number.
 * @param objectName The name, or `null` for an object without a name.
 * @since `VK_EXT_debug_utils`
 */
class VulkanDebugUtilsObjectNameInfoEXT @VulkanNativeInterop constructor(
  val objectType: VulkanObjectType,
  @property:VulkanNativeInterop val objectHandle: ULong,
  val objectName: String? = null,
) : VulkanPipelineShaderStageCreateInfoExtension, VulkanSamplerCreateInfoExtension {

  /** The [objectName] of the [vulkanObject]; `null` removes its name. */
  constructor(vulkanObject: VulkanObject, objectName: String?) :
    this(vulkanObject.objectType, vulkanObject.objectHandle, objectName)

  override fun equals(other: Any?): Boolean =
    other is VulkanDebugUtilsObjectNameInfoEXT &&
      objectType == other.objectType &&
      objectHandle == other.objectHandle &&
      objectName == other.objectName

  override fun hashCode(): Int = listOf(objectType, objectHandle, objectName).hashCode()

  override fun toString(): String =
    "VulkanDebugUtilsObjectNameInfoEXT(objectType=$objectType, objectHandle=$objectHandle, objectName=$objectName)"

  @VulkanModuleApi
  override fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> =
    scratch.writeVariable<VkDebugUtilsObjectNameInfoEXT> { writeTo(it, scratch) }.reinterpret()
}

@VulkanModuleApi
fun VulkanDebugUtilsObjectNameInfoEXT.writeTo(native: VkDebugUtilsObjectNameInfoEXT, scratch: ScratchBuffer) {
  native.sType = VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_NAME_INFO_EXT
  native.objectType = objectType.vulkanValue
  native.objectHandle = objectHandle
  native.pObjectName = objectName?.let(scratch::writeString)
}

internal fun readObjectNameInfo(native: VkDebugUtilsObjectNameInfoEXT) = VulkanDebugUtilsObjectNameInfoEXT(
  VulkanObjectType(native.objectType),
  native.objectHandle,
  native.pObjectName?.toKString(),
)
