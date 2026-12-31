@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.cinterop.VkShaderModuleCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderModuleCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeNumbers
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.reinterpret

/**
 * The Vulkan struct
 * [VkShaderModuleCreateInfo](https://registry.khronos.org/vulkan/specs/latest/man/html/VkShaderModuleCreateInfo.html).
 *
 * @param flags Reserved by Vulkan.
 * @param code The SPIR-V code, in an array as code is large and a list would have an object per number.
 * @param next Structs that extend this one
 * @since Vulkan 1.0
 */
data class VulkanShaderModuleCreateInfo(
  val flags: VulkanShaderModuleCreateFlags = VulkanShaderModuleCreateFlags.None,
  val code: UIntArray,
  val next: List<VulkanShaderModuleCreateInfoExtension> = emptyList(),
) : VulkanPipelineShaderStageCreateInfoExtension {

  override fun equals(other: Any?): Boolean =
    other is VulkanShaderModuleCreateInfo &&
      flags == other.flags &&
      code.contentEquals(other.code) &&
      next == other.next

  override fun hashCode(): Int = listOf(flags, code.contentHashCode(), next).hashCode()

  @VulkanModuleApi
  override fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> =
    scratch.writeVariable<VkShaderModuleCreateInfo> { writeTo(it, scratch) }.reinterpret()
}

@VulkanModuleApi
fun VulkanShaderModuleCreateInfo.writeTo(native: VkShaderModuleCreateInfo, scratch: ScratchBuffer) {
  native.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO
  native.flags = flags.vulkanValue
  native.codeSize = code.size.toULong() * UInt.SIZE_BYTES.toULong()
  native.pCode = scratch.writeNumbers(code)
  native.pNext = scratch.writeChain(next)
}
