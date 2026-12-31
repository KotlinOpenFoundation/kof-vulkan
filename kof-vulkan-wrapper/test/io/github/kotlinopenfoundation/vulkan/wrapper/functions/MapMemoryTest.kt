@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkMapMemory
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkMapMemory2
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_MEMORY_MAP_FAILED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_WHOLE_SIZE
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryMapInfo
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The memory that the fake driver maps and what it was called with; C functions cannot have a state of their own. */
private object MemoryDriver {
  var result = VK_SUCCESS
  var data: COpaquePointer? = null
  var arguments = emptyList<Long>()

  fun reset() {
    result = VK_SUCCESS
    data = null
    arguments = emptyList()
  }
}

private val mapMemory: PFN_vkMapMemory = staticCFunction { _, memory, offset, size, flags, data ->
  MemoryDriver.arguments = listOf(memory.toLong(), offset.toLong(), size.toLong(), flags.toLong())
  checkNotNull(data).pointed.value = MemoryDriver.data
  MemoryDriver.result
}

private val mapMemory2: PFN_vkMapMemory2 = staticCFunction { _, mapInfo, data ->
  val info = checkNotNull(mapInfo).pointed
  MemoryDriver.arguments = listOf(info.memory.toLong(), info.offset.toLong(), info.size.toLong(), info.flags.toLong())
  checkNotNull(data).pointed.value = MemoryDriver.data
  MemoryDriver.result
}

class MapMemoryTest {

  private val memory = deviceMemoryHandle(64)

  @BeforeTest
  fun resetDriver() {
    MemoryDriver.reset()
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf("vkMapMemory" to mapMemory, "vkMapMemory2" to mapMemory2)
  }

  @Test
  fun `the mapped memory has the address and the size of the range`() = memScoped {
    val array = allocArray<ByteVar>(16)
    MemoryDriver.data = array

    val mapped = vkMapMemory(deviceHandle(1), memory, offset = 256u, size = 16u)

    assertEquals<COpaquePointer>(array, mapped.nativePointer)
    assertEquals(16u, mapped.size)
    assertEquals(listOf(64L, 256L, 16L, 0L), MemoryDriver.arguments)
  }

  @Test
  fun `the range can be given by a struct`() = memScoped {
    val array = allocArray<ByteVar>(16)
    MemoryDriver.data = array

    val mapped = vkMapMemory2(deviceHandle(1), VulkanMemoryMapInfo(memory = memory, offset = 256u, size = 16u))

    assertEquals<COpaquePointer>(array, mapped.nativePointer)
    assertEquals(16u, mapped.size)
    assertEquals(listOf(64L, 256L, 16L, 0L), MemoryDriver.arguments)
  }

  @Test
  fun `the whole size is rejected before the call`() {
    val wholeRange = VulkanMemoryMapInfo(memory = memory, offset = 0u, size = VK_WHOLE_SIZE)

    val failures = listOf(
      assertFailsWith<IllegalArgumentException> {
        vkMapMemory(deviceHandle(1), memory, offset = 0u, size = VK_WHOLE_SIZE)
      },
      assertFailsWith<IllegalArgumentException> { vkMapMemory2(deviceHandle(1), wholeRange) },
    )

    failures.forEach { assertContains(it.message.orEmpty(), "instead of VK_WHOLE_SIZE") }
    assertEquals(emptyList(), MemoryDriver.arguments)
  }

  @Test
  fun `an error is thrown`() {
    MemoryDriver.result = VK_ERROR_MEMORY_MAP_FAILED
    val mapInfo = VulkanMemoryMapInfo(memory = memory, offset = 0u, size = 16u)

    val failures = listOf(
      assertFailsWith<VulkanException> { vkMapMemory(deviceHandle(1), memory, offset = 0u, size = 16u) },
      assertFailsWith<VulkanException> { vkMapMemory2(deviceHandle(1), mapInfo) },
    )

    assertEquals(listOf("vkMapMemory", "vkMapMemory2"), failures.map { it.functionName })
    failures.forEach { assertEquals(VulkanResult.ErrorMemoryMapFailed, it.result) }
  }
}
