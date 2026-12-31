@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCmdPushConstants
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCmdPushDescriptorSetWithTemplate
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCmdUpdateBuffer
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPipelineCacheData
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetQueryPoolResults
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkUpdateDescriptorSetWithTemplate
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_HOST_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_NOT_READY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUERY_RESULT_PARTIAL_BIT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SHADER_STAGE_COMPUTE_BIT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueryResultFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.commandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.descriptorSetHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.descriptorUpdateTemplateHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.pipelineCacheHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.pipelineLayoutHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.queryPoolHandle
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** What the fake driver returns and was called with; C functions cannot have a state of their own. */
private object DataDriver {
  var results = listOf(VK_SUCCESS)
  var data = byteArrayOf()
  var calls = 0
  var arguments = emptyList<Long>()

  fun reset() {
    results = listOf(VK_SUCCESS)
    data = byteArrayOf()
    calls = 0
    arguments = emptyList()
  }

  /** Returns the result for this call; the last one is repeated. */
  fun nextResult(): Int = results[minOf(calls++, results.lastIndex)]
}

private val pushConstants: PFN_vkCmdPushConstants = staticCFunction { _, layout, stages, offset, size, values ->
  DataDriver.arguments = listOf(layout.toLong(), stages.toLong(), offset.toLong(), size.toLong(), values.toLong())
  DataDriver.data = values?.readBytes(size.toInt()) ?: byteArrayOf()
}

private val updateBuffer: PFN_vkCmdUpdateBuffer = staticCFunction { _, buffer, offset, size, data ->
  DataDriver.arguments = listOf(buffer.toLong(), offset.toLong(), size.toLong(), data.toLong())
  DataDriver.data = data?.readBytes(size.toInt()) ?: byteArrayOf()
}

private val updateDescriptorSet: PFN_vkUpdateDescriptorSetWithTemplate = staticCFunction { _, set, template, data ->
  DataDriver.arguments = listOf(set.toLong(), template.toLong(), data.toLong())
}

private val pushDescriptorSet: PFN_vkCmdPushDescriptorSetWithTemplate =
  staticCFunction { _, template, layout, set, data ->
    DataDriver.arguments = listOf(template.toLong(), layout.toLong(), set.toLong(), data.toLong())
  }

/** Returns one more byte in each call for the data, as if pipelines were added meanwhile. */
private val getCacheData: PFN_vkGetPipelineCacheData = staticCFunction { _, _, dataSize, data ->
  val size = checkNotNull(dataSize).pointed
  if (data == null) {
    size.value = (DataDriver.data.size + DataDriver.calls).toULong()
    VK_SUCCESS
  } else {
    // the last byte is not used, as if the driver had returned only an estimate
    size.value = DataDriver.data.size.toULong()
    DataDriver.data.forEachIndexed { index, byte -> data.reinterpret<ByteVar>()[index] = byte }
    DataDriver.nextResult()
  }
}

private val getQueryResults: PFN_vkGetQueryPoolResults =
  staticCFunction { _, pool, first, count, dataSize, data, stride, flags ->
    DataDriver.arguments =
      listOf(pool.toLong(), first.toLong(), count.toLong(), dataSize.toLong(), stride.toLong(), flags.toLong())
    DataDriver.data.forEachIndexed { index, byte -> checkNotNull(data).reinterpret<ByteVar>()[index] = byte }
    DataDriver.nextResult()
  }

class CallWithDataTest {

  private val device = deviceHandle(1)
  private val commandBuffer = commandBufferHandle(16, device)

  @BeforeTest
  fun resetDriver() {
    DataDriver.reset()
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf(
      "vkCmdPushConstants" to pushConstants,
      "vkCmdUpdateBuffer" to updateBuffer,
      "vkUpdateDescriptorSetWithTemplate" to updateDescriptorSet,
      "vkCmdPushDescriptorSetWithTemplate" to pushDescriptorSet,
      "vkGetPipelineCacheData" to getCacheData,
      "vkGetQueryPoolResults" to getQueryResults,
    )
  }

  @Test
  fun `push constants are copied from an array`() {
    val values = byteArrayOf(1, 2, 3, 4)

    vkCmdPushConstants(commandBuffer, pipelineLayoutHandle(32), VulkanShaderStageFlags.Compute, 8u, values)

    assertEquals(listOf(32L, VK_SHADER_STAGE_COMPUTE_BIT.toLong(), 8L, 4L), DataDriver.arguments.dropLast(1))
    assertContentEquals(values, DataDriver.data)
  }

  @Test
  fun `push constants can be native memory`() = memScoped {
    val values = allocArrayOf(byteArrayOf(1, 2, 3, 4))

    vkCmdPushConstants(commandBuffer, pipelineLayoutHandle(32), VulkanShaderStageFlags.Compute, 8u, 4u, values)

    val expected = listOf(32L, VK_SHADER_STAGE_COMPUTE_BIT.toLong(), 8L, 4L, values.toLong())
    assertEquals(expected, DataDriver.arguments)
  }

  @Test
  fun `a buffer is updated from an array`() {
    val data = byteArrayOf(1, 2, 3, 4)

    vkCmdUpdateBuffer(commandBuffer, bufferHandle(32), dstOffset = 8u, data = data)

    assertEquals(listOf(32L, 8L, 4L), DataDriver.arguments.dropLast(1))
    assertContentEquals(data, DataDriver.data)
  }

  @Test
  fun `a buffer can be updated from native memory`() = memScoped {
    val data = allocArrayOf(byteArrayOf(1, 2, 3, 4))

    vkCmdUpdateBuffer(commandBuffer, bufferHandle(32), dstOffset = 8u, dataSize = 4u, data = data)

    assertEquals(listOf(32L, 8L, 4L, data.toLong()), DataDriver.arguments)
  }

  @Test
  fun `the data for a descriptor template is passed as it is`() = memScoped {
    val data = allocArray<ByteVar>(4)
    val template = descriptorUpdateTemplateHandle(48)

    vkUpdateDescriptorSetWithTemplate(device, descriptorSetHandle(32), template, data)
    assertEquals(listOf(32L, 48L, data.toLong()), DataDriver.arguments)

    vkCmdPushDescriptorSetWithTemplate(commandBuffer, template, pipelineLayoutHandle(64), 2u, data)
    assertEquals(listOf(48L, 64L, 2L, data.toLong()), DataDriver.arguments)
  }

  @Test
  fun `the data of a pipeline cache is queried again if it grew`() {
    DataDriver.data = byteArrayOf(1, 2, 3)
    DataDriver.results = listOf(VK_INCOMPLETE, VK_SUCCESS)

    assertContentEquals(byteArrayOf(1, 2, 3), vkGetPipelineCacheData(device, pipelineCacheHandle(32)))
    assertEquals(2, DataDriver.calls)
  }

  @Test
  fun `a pipeline cache without data returns an empty array`() {
    assertContentEquals(byteArrayOf(), vkGetPipelineCacheData(device, pipelineCacheHandle(32)))
    assertEquals(0, DataDriver.calls)
  }

  @Test
  fun `an error of a query for data is thrown`() {
    DataDriver.data = byteArrayOf(1)
    DataDriver.results = listOf(VK_ERROR_OUT_OF_HOST_MEMORY)

    val failures = listOf(
      assertFailsWith<VulkanException> { vkGetPipelineCacheData(device, pipelineCacheHandle(32)) },
      assertFailsWith<VulkanException> { vkGetQueryPoolResults(device, queryPoolHandle(32), 0u, 1u, 4u, 4u) },
    )

    assertEquals(listOf("vkGetPipelineCacheData", "vkGetQueryPoolResults"), failures.map { it.functionName })
    failures.forEach { assertEquals(VulkanResult.ErrorOutOfHostMemory, it.result) }
  }

  @Test
  fun `query results that do not fit are rejected`() {
    val pool = queryPoolHandle(32)
    val withAvailability = VulkanQueryResultFlags.Result64 + VulkanQueryResultFlags.WithAvailability

    assertFailsWith<IllegalArgumentException> { vkGetQueryPoolResults(device, pool, 0u, 1u, 3u, 4u) }
    assertFailsWith<IllegalArgumentException> { vkGetQueryPoolResults(device, pool, 0u, 3u, 11u, 4u) }
    assertFailsWith<IllegalArgumentException> { vkGetQueryPoolResults(device, pool, 0u, 3u, 12u, ULong.MAX_VALUE) }
    assertFailsWith<IllegalArgumentException> {
      vkGetQueryPoolResults(device, pool, 0u, 2u, 31u, 16u, withAvailability)
    }
    assertFailsWith<IllegalArgumentException> { vkGetQueryPoolResults(device, pool, 0u, 1u, 0x8000_0000u, 4u) }
    assertEquals(12, vkGetQueryPoolResults(device, pool, 0u, 3u, 12u, 4u).data.size)
    assertEquals(32, vkGetQueryPoolResults(device, pool, 0u, 2u, 32u, 16u, withAvailability).data.size)
  }

  @Test
  fun `numbers behind the size of the query results are ignored`() {
    // as many numbers of 64 bits as a query of pipeline statistics can have, with the availability
    DataDriver.data = ByteArray(33 * ULong.SIZE_BYTES) { 1 }

    val results = vkGetQueryPoolResults(device, queryPoolHandle(32), 0u, 1u, dataSize = 4u, stride = 4u)

    assertContentEquals(byteArrayOf(1, 1, 1, 1), results.data)
    assertEquals(4L, DataDriver.arguments[3])
  }

  @Test
  fun `results that are not ready are returned with those that are`() {
    DataDriver.data = byteArrayOf(5, 0, 0, 0)
    DataDriver.results = listOf(VK_NOT_READY)

    val results = vkGetQueryPoolResults(
      device,
      queryPoolHandle(32),
      firstQuery = 1u,
      queryCount = 2u,
      dataSize = 8u,
      stride = 4u,
      flags = VulkanQueryResultFlags.Partial,
    )

    assertEquals(VulkanResult.NotReady, results.result)
    assertContentEquals(uintArrayOf(5u, 0u), results.toUIntArray())
    assertEquals(listOf(32L, 1L, 2L, 8L, 4L, VK_QUERY_RESULT_PARTIAL_BIT.toLong()), DataDriver.arguments)
  }

  @Test
  fun `query results can be written to native memory`() = memScoped {
    DataDriver.data = byteArrayOf(5, 6)
    val data = allocArray<ByteVar>(4)

    val result = vkGetQueryPoolResults(device, queryPoolHandle(32), 0u, 1u, dataSize = 4u, data = data, stride = 4u)

    assertEquals(VulkanResult.Success, result)
    assertContentEquals(byteArrayOf(5, 6, 0, 0), data.readBytes(4))
  }

  @Test
  fun `sizes that no array can have are rejected before the call`() {
    listOf(0uL, 1uL shl 31, ULong.MAX_VALUE).forEach { size ->
      assertFailsWith<IllegalArgumentException>("$size") {
        vkGetQueryPoolResults(device, queryPoolHandle(32), 0u, 1u, dataSize = size, stride = 4u)
      }
    }
    assertEquals(0, DataDriver.calls)
  }

  @Test
  fun `query results are numbers of 32 or 64 bits`() {
    val results = VulkanQueryPoolResults(VulkanResult.Success, byteArrayOf(1, 0, 0, 0, 0, 0, 0, -128))

    assertContentEquals(uintArrayOf(1u, 0x8000_0000u), results.toUIntArray())
    assertContentEquals(ulongArrayOf(0x8000_0000_0000_0001u), results.toULongArray())
    assertContentEquals(ulongArrayOf(), VulkanQueryPoolResults(VulkanResult.NotReady, byteArrayOf()).toULongArray())
  }

  @Test
  fun `query results that are not a multiple of the number size are rejected`() {
    val results = VulkanQueryPoolResults(VulkanResult.Success, ByteArray(12))

    assertEquals(3, results.toUIntArray().size)
    assertFailsWith<IllegalStateException> { results.toULongArray() }
  }
}
