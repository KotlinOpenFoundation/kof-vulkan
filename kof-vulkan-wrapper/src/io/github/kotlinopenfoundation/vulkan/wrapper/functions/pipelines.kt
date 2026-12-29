@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkComputePipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineCacheHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.allocateList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.readList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeList
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanComputePipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.invoke

/**
 * The Vulkan function `vkCreateGraphicsPipelines`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCreateGraphicsPipelines.html).
 *
 * If one of the pipelines cannot be created, all others are destroyed before the exception is thrown.
 * This includes pipelines that would have to be compiled although a flag forbids it,
 * see [vkCreateGraphicsPipelinesOrNulls].
 *
 * Other threads must not use at the same time:
 * - `pipelineCache`, in some cases
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.PipelineCompileRequired]
 * @since Vulkan 1.0
 */
fun vkCreateGraphicsPipelines(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle? = null,
  createInfos: List<VulkanGraphicsPipelineCreateInfo>,
): List<VulkanPipelineHandle> = createGraphicsPipelines(device, pipelineCache, createInfos).allOrThrow()

/**
 * Like [vkCreateGraphicsPipelines], but returns `null` for the pipelines that would have to be compiled
 * although their flags contain `VulkanPipelineCreateFlags.FailOnPipelineCompileRequired`.
 * With `EarlyReturnOnFailure` those after the first one of them are `null` too.
 *
 * Other threads must not use at the same time:
 * - `pipelineCache`, in some cases
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory] or [VulkanResult.ErrorOutOfDeviceMemory]
 * @since Vulkan 1.3
 */
fun vkCreateGraphicsPipelinesOrNulls(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle? = null,
  createInfos: List<VulkanGraphicsPipelineCreateInfo>,
): List<VulkanPipelineHandle?> = createGraphicsPipelines(device, pipelineCache, createInfos).existingOrThrow()

private fun createGraphicsPipelines(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle?,
  createInfos: List<VulkanGraphicsPipelineCreateInfo>,
): PipelineCreation {
  val functions = device.functions
  val function = functions.vkCreateGraphicsPipelines
    ?: functions.source.notAvailable("vkCreateGraphicsPipelines")
  return withScratchBuffer { scratch ->
    val size = createInfos.size
    val nativeCreateInfos = scratch.writeList<_, VkGraphicsPipelineCreateInfo>(createInfos, size) { value, variable ->
      value.writeTo(variable, scratch)
    }
    val nativePipelines = scratch.allocateList<VkPipelineVar>(size.toUInt())
    val result = function(
      device.nativePointer,
      pipelineCache?.nativePointer,
      size.toUInt(),
      nativeCreateInfos,
      null,
      nativePipelines,
    )
    PipelineCreation(
      "vkCreateGraphicsPipelines",
      device,
      VulkanResult(result),
      nativePipelines.readList(size.toUInt()) { array, index -> array[index]?.let(::VulkanPipelineHandle) },
    )
  }
}

/**
 * The Vulkan function `vkCreateComputePipelines`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCreateComputePipelines.html).
 *
 * If one of the pipelines cannot be created, all others are destroyed before the exception is thrown.
 * This includes pipelines that would have to be compiled although a flag forbids it,
 * see [vkCreateComputePipelinesOrNulls].
 *
 * Other threads must not use at the same time:
 * - `pipelineCache`, in some cases
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory]
 * or [VulkanResult.PipelineCompileRequired]
 * @since Vulkan 1.0
 */
fun vkCreateComputePipelines(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle? = null,
  createInfos: List<VulkanComputePipelineCreateInfo>,
): List<VulkanPipelineHandle> = createComputePipelines(device, pipelineCache, createInfos).allOrThrow()

/**
 * Like [vkCreateComputePipelines], but returns `null` for the pipelines that would have to be compiled
 * although their flags contain `VulkanPipelineCreateFlags.FailOnPipelineCompileRequired`.
 * With `EarlyReturnOnFailure` those after the first one of them are `null` too.
 *
 * Other threads must not use at the same time:
 * - `pipelineCache`, in some cases
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory] or [VulkanResult.ErrorOutOfDeviceMemory]
 * @since Vulkan 1.3
 */
fun vkCreateComputePipelinesOrNulls(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle? = null,
  createInfos: List<VulkanComputePipelineCreateInfo>,
): List<VulkanPipelineHandle?> = createComputePipelines(device, pipelineCache, createInfos).existingOrThrow()

private fun createComputePipelines(
  device: VulkanDeviceHandle,
  pipelineCache: VulkanPipelineCacheHandle?,
  createInfos: List<VulkanComputePipelineCreateInfo>,
): PipelineCreation {
  val functions = device.functions
  val function = functions.vkCreateComputePipelines
    ?: functions.source.notAvailable("vkCreateComputePipelines")
  return withScratchBuffer { scratch ->
    val size = createInfos.size
    val nativeCreateInfos = scratch.writeList<_, VkComputePipelineCreateInfo>(createInfos, size) { value, variable ->
      value.writeTo(variable, scratch)
    }
    val nativePipelines = scratch.allocateList<VkPipelineVar>(size.toUInt())
    val result = function(
      device.nativePointer,
      pipelineCache?.nativePointer,
      size.toUInt(),
      nativeCreateInfos,
      null,
      nativePipelines,
    )
    PipelineCreation(
      "vkCreateComputePipelines",
      device,
      VulkanResult(result),
      nativePipelines.readList(size.toUInt()) { array, index -> array[index]?.let(::VulkanPipelineHandle) },
    )
  }
}

/**
 * The result of a call that creates pipelines, of which each one can fail.
 *
 * @param pipelines The pipelines in the order of their create infos, with `null` for those that were not created.
 */
private class PipelineCreation(
  private val functionName: String,
  private val device: VulkanDeviceHandle,
  private val result: VulkanResult,
  private val pipelines: List<VulkanPipelineHandle?>,
) {

  fun allOrThrow(): List<VulkanPipelineHandle> {
    if (result != VulkanResult.Success) throwAfterCleanup()
    return pipelines.mapIndexed { index, pipeline ->
      checkNotNull(pipeline) { "$functionName was successful, but returned no pipeline $index" }
    }
  }

  fun existingOrThrow(): List<VulkanPipelineHandle?> {
    if (result.vulkanValue < 0) throwAfterCleanup()
    return pipelines
  }

  /** The caller gets no handles together with the exception, so nobody else could destroy the pipelines. */
  private fun throwAfterCleanup(): Nothing {
    pipelines.filterNotNull().forEach { vkDestroyPipeline(device, it) }
    throw VulkanException(functionName, result)
  }
}
