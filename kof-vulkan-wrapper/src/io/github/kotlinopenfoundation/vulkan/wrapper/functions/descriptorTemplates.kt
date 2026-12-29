@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDescriptorSetHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDescriptorUpdateTemplateHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineLayoutHandle
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke

/**
 * The Vulkan function `vkUpdateDescriptorSetWithTemplate`.
 * See its
 * [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkUpdateDescriptorSetWithTemplate.html).
 *
 * The [data] has the layout that the template describes with offsets and strides, so its size is not known.
 * It has to be valid until the call returns, and large enough, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `descriptorSet`, in some cases
 *
 * @since Vulkan 1.1
 */
@VulkanNativeInterop
fun vkUpdateDescriptorSetWithTemplate(
  device: VulkanDeviceHandle,
  descriptorSet: VulkanDescriptorSetHandle,
  descriptorUpdateTemplate: VulkanDescriptorUpdateTemplateHandle,
  data: COpaquePointer,
) {
  val functions = device.functions
  val function = functions.vkUpdateDescriptorSetWithTemplate
    ?: functions.source.notAvailable("vkUpdateDescriptorSetWithTemplate")
  function(device.nativePointer, descriptorSet.nativePointer, descriptorUpdateTemplate.nativePointer, data)
}

/**
 * The Vulkan function `vkCmdPushDescriptorSetWithTemplate`.
 * See its
 * [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCmdPushDescriptorSetWithTemplate.html).
 *
 * The [data] has the layout that the template describes with offsets and strides, so its size is not known.
 * It has to be valid until the call returns, and large enough, which is not checked.
 *
 * Other threads must not use at the same time:
 * - `commandBuffer`
 *
 * @since Vulkan 1.4
 */
@VulkanNativeInterop
fun vkCmdPushDescriptorSetWithTemplate(
  commandBuffer: VulkanCommandBufferHandle,
  descriptorUpdateTemplate: VulkanDescriptorUpdateTemplateHandle,
  layout: VulkanPipelineLayoutHandle,
  set: UInt,
  data: COpaquePointer,
) {
  val functions = commandBuffer.device.functions
  val function = functions.vkCmdPushDescriptorSetWithTemplate
    ?: functions.source.notAvailable("vkCmdPushDescriptorSetWithTemplate")
  function(
    commandBuffer.nativePointer,
    descriptorUpdateTemplate.nativePointer,
    layout.nativePointer,
    set,
    data,
  )
}
