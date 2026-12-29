@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateComputePipelines
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateGraphicsPipelines
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkDestroyPipeline
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_DEVICE_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_PIPELINE_COMPILE_REQUIRED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineCache
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineVar
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.pipelineCacheHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.pipelineHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanSubpassIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanComputePipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineShaderStageCreateInfo
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.set
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toLong
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What the fake driver returns and was called with; C functions cannot have a state of their own. */
private object PipelineDriver {
  var result = VK_SUCCESS

  /** The addresses of the pipelines, with zero for those that are not created. */
  var created = emptyList<Long>()

  var cache = 0L
  val structureTypes = mutableListOf<UInt>()
  val destroyed = mutableListOf<Long>()

  fun reset() {
    result = VK_SUCCESS
    created = emptyList()
    cache = 0L
    structureTypes.clear()
    destroyed.clear()
  }

  fun create(cache: VkPipelineCache?, count: UInt, pipelines: CPointer<VkPipelineVar>?): Int {
    check(count.toInt() == created.size) { "$count pipelines were requested instead of ${created.size}" }
    this.cache = cache.toLong()
    created.forEachIndexed { index, address -> checkNotNull(pipelines)[index] = address.toCPointer() }
    return result
  }
}

private val createGraphicsPipelines: PFN_vkCreateGraphicsPipelines =
  staticCFunction { _, cache, count, createInfos, _, pipelines ->
    for (index in 0 until count.toInt()) PipelineDriver.structureTypes += checkNotNull(createInfos)[index].sType
    PipelineDriver.create(cache, count, pipelines)
  }

private val createComputePipelines: PFN_vkCreateComputePipelines =
  staticCFunction { _, cache, count, createInfos, _, pipelines ->
    for (index in 0 until count.toInt()) PipelineDriver.structureTypes += checkNotNull(createInfos)[index].sType
    PipelineDriver.create(cache, count, pipelines)
  }

private val destroyPipeline: PFN_vkDestroyPipeline = staticCFunction { _, pipeline, _ ->
  PipelineDriver.destroyed += pipeline.toLong()
}

class CreatePipelinesTest {

  private val graphics = VulkanGraphicsPipelineCreateInfo(subpass = VulkanSubpassIndex(0u))
  private val compute = VulkanComputePipelineCreateInfo(
    stage = VulkanPipelineShaderStageCreateInfo(stage = VulkanShaderStageFlags.Compute, name = "main"),
  )

  @BeforeTest
  fun resetDriver() {
    PipelineDriver.reset()
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf(
      "vkCreateGraphicsPipelines" to createGraphicsPipelines,
      "vkCreateComputePipelines" to createComputePipelines,
      "vkDestroyPipeline" to destroyPipeline,
    )
  }

  @Test
  fun `all created pipelines are returned in their order`() {
    PipelineDriver.created = listOf(16, 32)

    val pipelines = vkCreateGraphicsPipelines(deviceHandle(1), pipelineCacheHandle(64), listOf(graphics, graphics))

    assertEquals(listOf(pipelineHandle(16), pipelineHandle(32)), pipelines)
    assertEquals(64L, PipelineDriver.cache)
    assertEquals(List(2) { VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO }, PipelineDriver.structureTypes)
    assertEquals(emptyList(), PipelineDriver.destroyed)
  }

  @Test
  fun `compute pipelines are created without a cache`() {
    PipelineDriver.created = listOf(16)

    assertEquals(
      listOf(pipelineHandle(16)),
      vkCreateComputePipelines(deviceHandle(1), createInfos = listOf(compute)),
    )
    assertEquals(0L, PipelineDriver.cache)
    assertEquals(listOf(VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO), PipelineDriver.structureTypes)
  }

  @Test
  fun `an error destroys the pipelines that were created nevertheless`() {
    val createFunctions = listOf<(VulkanDeviceHandle) -> Any>(
      { vkCreateGraphicsPipelines(it, createInfos = listOf(graphics, graphics, graphics)) },
      { vkCreateGraphicsPipelinesOrNulls(it, createInfos = listOf(graphics, graphics, graphics)) },
      { vkCreateComputePipelines(it, createInfos = listOf(compute, compute, compute)) },
      { vkCreateComputePipelinesOrNulls(it, createInfos = listOf(compute, compute, compute)) },
    )

    createFunctions.forEach { create ->
      PipelineDriver.reset()
      PipelineDriver.created = listOf(16, 0, 48)
      PipelineDriver.result = VK_ERROR_OUT_OF_DEVICE_MEMORY

      val failure = assertFailsWith<VulkanException> { create(deviceHandle(1)) }

      assertEquals(VulkanResult.ErrorOutOfDeviceMemory, failure.result)
      assertEquals(listOf(16L, 48L), PipelineDriver.destroyed)
    }
  }

  @Test
  fun `a pipeline that would have to be compiled is an error`() {
    PipelineDriver.created = listOf(16, 0)
    PipelineDriver.result = VK_PIPELINE_COMPILE_REQUIRED

    val failure = assertFailsWith<VulkanException> {
      vkCreateGraphicsPipelines(deviceHandle(1), createInfos = listOf(graphics, graphics))
    }

    assertEquals("vkCreateGraphicsPipelines failed with PipelineCompileRequired", failure.message)
    assertEquals(listOf(16L), PipelineDriver.destroyed)
  }

  @Test
  fun `a pipeline that would have to be compiled can be returned as null`() {
    PipelineDriver.created = listOf(16, 0)
    PipelineDriver.result = VK_PIPELINE_COMPILE_REQUIRED
    val device = deviceHandle(1)

    val expected = listOf(pipelineHandle(16), null)
    assertEquals(expected, vkCreateGraphicsPipelinesOrNulls(device, createInfos = listOf(graphics, graphics)))
    assertEquals(expected, vkCreateComputePipelinesOrNulls(device, createInfos = listOf(compute, compute)))
    assertEquals(emptyList(), PipelineDriver.destroyed)
  }

  @Test
  fun `no pipelines are created for an empty list`() {
    assertEquals(emptyList(), vkCreateGraphicsPipelines(deviceHandle(1), createInfos = emptyList()))
  }
}
