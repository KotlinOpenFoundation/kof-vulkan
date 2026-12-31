@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import kotlinx.cinterop.CPointed
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toCPointer

fun instanceHandle(
  address: Long,
  apiVersion: VulkanApiVersion = VulkanApiVersion.V1_4,
  enabledExtensions: List<String> = emptyList(),
) = VulkanInstanceHandle(pointer(address), FakeVulkan.loader, apiVersion, enabledExtensions)

fun physicalDeviceHandle(address: Long, instance: VulkanInstanceHandle = instanceHandle(1)) =
  VulkanPhysicalDeviceHandle(pointer(address), instance)

fun deviceHandle(
  address: Long,
  instance: VulkanInstanceHandle = instanceHandle(1),
  enabledExtensions: List<String> = emptyList(),
) = VulkanDeviceHandle(pointer(address), physicalDeviceHandle(2, instance), enabledExtensions)

fun queueHandle(address: Long, device: VulkanDeviceHandle) = VulkanQueueHandle(pointer(address), device)

fun bufferHandle(address: Long) = VulkanBufferHandle(pointer(address))

fun commandBufferHandle(address: Long, device: VulkanDeviceHandle) =
  VulkanCommandBufferHandle(pointer(address), device)

fun renderPassHandle(address: Long) = VulkanRenderPassHandle(pointer(address))

fun bufferViewHandle(address: Long) = VulkanBufferViewHandle(pointer(address))

fun descriptorSetHandle(address: Long) = VulkanDescriptorSetHandle(pointer(address))

fun descriptorSetLayoutHandle(address: Long) = VulkanDescriptorSetLayoutHandle(pointer(address))

fun semaphoreHandle(address: Long) = VulkanSemaphoreHandle(pointer(address))

fun imageViewHandle(address: Long) = VulkanImageViewHandle(pointer(address))

fun fenceHandle(address: Long) = VulkanFenceHandle(pointer(address))

fun privateDataSlotHandle(address: Long) = VulkanPrivateDataSlotHandle(pointer(address))

fun commandPoolHandle(address: Long) = VulkanCommandPoolHandle(pointer(address))

fun deviceMemoryHandle(address: Long) = VulkanDeviceMemoryHandle(pointer(address))

fun pipelineHandle(address: Long) = VulkanPipelineHandle(pointer(address))

fun pipelineCacheHandle(address: Long) = VulkanPipelineCacheHandle(pointer(address))

fun pipelineLayoutHandle(address: Long) = VulkanPipelineLayoutHandle(pointer(address))

fun queryPoolHandle(address: Long) = VulkanQueryPoolHandle(pointer(address))

fun descriptorUpdateTemplateHandle(address: Long) = VulkanDescriptorUpdateTemplateHandle(pointer(address))

fun samplerHandle(address: Long) = VulkanSamplerHandle(pointer(address))

fun VulkanObject.address(): ULong = objectHandle

/** The address is never accessed. */
private fun <T : CPointed> pointer(address: Long): CPointer<T> = checkNotNull(address.toCPointer())
