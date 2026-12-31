@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET
import io.github.kotlinopenfoundation.vulkan.cinterop.VkWriteDescriptorSet
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDescriptorType
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferViewHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDescriptorSetHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeList
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.value

/**
 * The Vulkan struct
 * [VkWriteDescriptorSet](https://registry.khronos.org/vulkan/specs/latest/man/html/VkWriteDescriptorSet.html).
 *
 * In C, [descriptorType] determines which of three arrays Vulkan reads.
 * Here each of them is a variant, which has to match the type.
 *
 * @since Vulkan 1.0
 */
sealed interface VulkanWriteDescriptorSet {

  /** The descriptor set to write, or `null` for push descriptors, which have none. */
  val dstSet: VulkanDescriptorSetHandle?

  /** The number of the binding in the layout of the set. */
  val dstBinding: UInt

  /** The first array element of the binding to write. */
  val dstArrayElement: UInt

  val descriptorType: VulkanDescriptorType

  /** Structs that extend this one. */
  val next: List<VulkanWriteDescriptorSetExtension>

  /**
   * For samplers, images and input attachments.
   *
   * @param imageInfos One for each descriptor.
   */
  data class Images(
    override val dstSet: VulkanDescriptorSetHandle?,
    override val dstBinding: UInt,
    override val dstArrayElement: UInt,
    override val descriptorType: VulkanDescriptorType,
    val imageInfos: List<VulkanDescriptorImageInfo>,
    override val next: List<VulkanWriteDescriptorSetExtension> = emptyList(),
  ) : VulkanWriteDescriptorSet

  /**
   * For uniform and storage buffers, also dynamic ones.
   *
   * @param bufferInfos One for each descriptor.
   */
  data class Buffers(
    override val dstSet: VulkanDescriptorSetHandle?,
    override val dstBinding: UInt,
    override val dstArrayElement: UInt,
    override val descriptorType: VulkanDescriptorType,
    val bufferInfos: List<VulkanDescriptorBufferInfo>,
    override val next: List<VulkanWriteDescriptorSetExtension> = emptyList(),
  ) : VulkanWriteDescriptorSet

  /**
   * For uniform and storage texel buffers.
   *
   * @param texelBufferViews A view can only be `null` with the feature `nullDescriptor`.
   */
  data class TexelBuffers(
    override val dstSet: VulkanDescriptorSetHandle?,
    override val dstBinding: UInt,
    override val dstArrayElement: UInt,
    override val descriptorType: VulkanDescriptorType,
    val texelBufferViews: List<VulkanBufferViewHandle?>,
    override val next: List<VulkanWriteDescriptorSetExtension> = emptyList(),
  ) : VulkanWriteDescriptorSet

  /**
   * For descriptors whose data is in the chain, e.g. in [VulkanWriteDescriptorSetInlineUniformBlock].
   *
   * @param descriptorCount The number of descriptors, or of bytes for inline uniform blocks.
   */
  data class ChainedData(
    override val dstSet: VulkanDescriptorSetHandle?,
    override val dstBinding: UInt,
    override val dstArrayElement: UInt,
    val descriptorCount: UInt,
    override val descriptorType: VulkanDescriptorType,
    override val next: List<VulkanWriteDescriptorSetExtension>,
  ) : VulkanWriteDescriptorSet
}

@VulkanModuleApi
fun VulkanWriteDescriptorSet.writeTo(native: VkWriteDescriptorSet, scratch: ScratchBuffer) {
  native.sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET
  native.dstSet = dstSet?.nativePointer
  native.dstBinding = dstBinding
  native.dstArrayElement = dstArrayElement
  native.descriptorType = descriptorType.vulkanValue
  native.pImageInfo = null
  native.pBufferInfo = null
  native.pTexelBufferView = null
  writeDescriptorsTo(native, scratch)
  native.pNext = scratch.writeChain(next)
}

@OptIn(VulkanModuleApi::class)
private fun VulkanWriteDescriptorSet.writeDescriptorsTo(native: VkWriteDescriptorSet, scratch: ScratchBuffer) {
  when (this) {
    is VulkanWriteDescriptorSet.Images -> {
      val size = imageInfos.size
      native.descriptorCount = size.toUInt()
      native.pImageInfo = scratch.writeList(imageInfos, size) { value, variable -> value.writeTo(variable, scratch) }
    }

    is VulkanWriteDescriptorSet.Buffers -> {
      val size = bufferInfos.size
      native.descriptorCount = size.toUInt()
      native.pBufferInfo = scratch.writeList(bufferInfos, size) { value, variable -> value.writeTo(variable, scratch) }
    }

    is VulkanWriteDescriptorSet.TexelBuffers -> {
      val size = texelBufferViews.size
      native.descriptorCount = size.toUInt()
      native.pTexelBufferView =
        scratch.writeList(texelBufferViews, size) { value, variable -> variable.value = value?.nativePointer }
    }

    is VulkanWriteDescriptorSet.ChainedData -> native.descriptorCount = descriptorCount
  }
}
