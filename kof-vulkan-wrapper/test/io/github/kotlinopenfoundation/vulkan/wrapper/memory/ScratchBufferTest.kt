@file:OptIn(
  ExperimentalForeignApi::class,
  NativeRuntimeApi::class,
  ObsoleteWorkersApi::class,
  VulkanModuleApi::class,
)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.LongVar
import kotlinx.cinterop.NativeFreeablePlacement
import kotlinx.cinterop.NativePointed
import kotlinx.cinterop.NativePtr
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import kotlinx.cinterop.set
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import platform.posix.usleep
import kotlin.concurrent.AtomicInt
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScratchBufferTest {

  @Test
  fun `memory is reused after the call returned`() {
    val first = withScratchBuffer { it.alloc<LongVar>().ptr.toLong() }
    val second = withScratchBuffer { it.alloc<LongVar>().ptr.toLong() }

    assertEquals(first, second)
  }

  @Test
  fun `reused memory is zeroed`() {
    withScratchBuffer { it.alloc<LongVar>().value = -1 }

    assertEquals(0, withScratchBuffer { it.alloc<LongVar>().value })
  }

  @Test
  fun `memory is aligned`() {
    val buffer = ScratchBuffer()
    val _ = buffer.alloc(size = 1, align = 1)

    assertEquals(0, buffer.alloc<LongVar>().ptr.toLong() % 8)
    assertEquals(0, buffer.alloc(size = 1, align = 16).rawPtr.toLong() % 16)
  }

  @Test
  fun `a nested call keeps the memory of the outer call`() {
    withScratchBuffer { outer ->
      val variable = outer.alloc<IntVar>()
      variable.value = 1

      withScratchBuffer { inner -> inner.alloc<IntVar>().value = 2 }
      val next = outer.alloc<IntVar>()

      assertEquals(1, variable.value)
      assertEquals(variable.ptr.toLong() + 4, next.ptr.toLong())
    }
  }

  @Test
  fun `memory is released if the call throws`() {
    val before = threadScratchBuffer.usedSize

    assertFailsWith<IllegalStateException> {
      withScratchBuffer {
        val _ = it.alloc<LongVar>()
        error("failed")
      }
    }

    assertEquals(before, threadScratchBuffer.usedSize)
  }

  @Test
  fun `memory that does not fit is zeroed and usable`() {
    val size = 100_000

    withScratchBuffer { buffer ->
      val array = buffer.allocArray<ByteVar>(size)

      assertTrue((0 until size).all { array[it] == 0.toByte() })
      array[size - 1] = 1
      assertEquals(1, buffer.heapAllocationCount)
    }

    assertEquals(0, threadScratchBuffer.heapAllocationCount)
  }

  @Test
  fun `the whole capacity is usable without the heap`() {
    val heap = CountingHeap()
    val buffer = ScratchBuffer(capacity = 32, heap)

    val _ = buffer.alloc(size = 32, align = 8)
    assertEquals(0, buffer.heapAllocationCount)

    val _ = buffer.alloc(size = 1, align = 1)
    assertEquals(1, buffer.heapAllocationCount)
  }

  @Test
  fun `only the heap memory of the inner call is released`() {
    val heap = CountingHeap()
    val buffer = ScratchBuffer(capacity = 16, heap)
    val outer = buffer.alloc(size = 100, align = 8)
    val (usedSize, heapAllocationCount) = buffer.usedSize to buffer.heapAllocationCount

    val _ = buffer.alloc(size = 100, align = 8)
    val inner = heap.lastAllocated
    val _ = buffer.alloc(size = 100, align = 8)
    buffer.releaseTo(usedSize, heapAllocationCount, usedStructCount = 0, resourceCount = 0)

    assertEquals(1, buffer.heapAllocationCount)
    assertEquals(2, heap.freed.size)
    assertTrue(inner in heap.freed)
    assertTrue(outer.rawPtr !in heap.freed)
  }

  @Test
  fun `memory after an allocation that did not fit is taken from the buffer again`() {
    val buffer = ScratchBuffer(capacity = 16)

    val _ = buffer.alloc(size = 100, align = 8)
    val _ = buffer.alloc(size = 16, align = 8)

    assertEquals(1, buffer.heapAllocationCount)
  }

  @Test
  fun `resources are closed in reverse order when their call returns or throws`() {
    val closed = mutableListOf<String>()

    withScratchBuffer { outer ->
      outer.closeAfterCall(AutoCloseable { closed += "outer" })
      assertFailsWith<IllegalStateException> {
        withScratchBuffer<Unit> { inner ->
          inner.closeAfterCall(AutoCloseable { closed += "first" })
          inner.closeAfterCall(AutoCloseable { closed += "second" })
          error("the call failed")
        }
      }
      assertEquals(listOf("second", "first"), closed)
    }

    assertEquals(listOf("second", "first", "outer"), closed)
  }

  @Test
  fun `resources that were taken are not closed`() {
    val closed = mutableListOf<String>()

    val taken = withScratchBuffer { buffer ->
      buffer.closeAfterCall(AutoCloseable { closed += "first" })
      val resourceCount = buffer.resourceCount
      buffer.closeAfterCall(AutoCloseable { closed += "second" })
      buffer.takeResources(resourceCount)
    }

    assertEquals(listOf("first"), closed)
    taken.single().close()
    assertEquals(listOf("first", "second"), closed)
  }

  @Test
  fun `invalid sizes and alignments are rejected`() {
    val buffer = ScratchBuffer()

    assertFailsWith<IllegalArgumentException> { buffer.alloc(size = -1, align = 8) }
    assertFailsWith<IllegalArgumentException> { buffer.alloc(size = 1, align = 0) }
    assertFailsWith<IllegalArgumentException> { buffer.alloc(size = 1, align = 32) }
  }

  @Test
  fun `a struct can only be used once in a call and the calls inside of it`() {
    withScratchBuffer { buffer ->
      val struct = buffer.alloc<VkBaseOutStructure>().ptr
      buffer.useOnce(struct)

      assertFailsWith<IllegalArgumentException> { buffer.useOnce(struct) }
      assertFailsWith<IllegalArgumentException> { withScratchBuffer { it.useOnce(struct) } }
    }
  }

  @Test
  fun `a struct can be used again after a call returned or failed`() {
    withScratchBuffer { buffer ->
      val struct = buffer.alloc<VkBaseOutStructure>().ptr

      withScratchBuffer { it.useOnce(struct) }
      assertFailsWith<IllegalStateException> {
        withScratchBuffer {
          it.useOnce(struct)
          error("The call fails")
        }
      }
      withScratchBuffer { it.useOnce(struct) }
    }
  }

  @Test
  fun `the link of a struct is removed before and after a call`() {
    withScratchBuffer { buffer ->
      val struct = buffer.alloc<VkBaseOutStructure>()
      struct.pNext = struct.ptr

      withScratchBuffer {
        it.useOnce(struct.ptr)
        assertNull(struct.pNext)
        struct.pNext = it.alloc<VkBaseOutStructure>().ptr
      }

      assertNull(struct.pNext)
    }
  }

  @Test
  fun `threads have different buffers`() {
    val worker = Worker.start()
    try {
      withScratchBuffer { buffer ->
        val variable = buffer.alloc<LongVar>()
        variable.value = 1

        val otherAddress = worker.execute(TransferMode.SAFE, {}) {
          withScratchBuffer { other ->
            val otherVariable = other.alloc<LongVar>()
            otherVariable.value = 2
            otherVariable.ptr.toLong()
          }
        }.result

        assertNotEquals(variable.ptr.toLong(), otherAddress)
        assertEquals(1, variable.value)
      }
    } finally {
      worker.requestTermination().result
    }
  }

  @Test
  fun `the memory is freed after the buffer was garbage collected`() {
    val heap = CountingHeap()
    createUnreachableBuffer(heap)

    // cleaners run asynchronously after the garbage collection
    repeat(100) {
      GC.collect()
      if (heap.freeCount.value == 0) usleep(20_000u)
    }

    assertEquals(1, heap.freeCount.value)
  }

  /** A function of its own, so that no local variable of the test keeps the buffer. */
  private fun createUnreachableBuffer(heap: CountingHeap) {
    val _ = ScratchBuffer(capacity = 16, heap).alloc(size = 8, align = 8)
  }
}

private class CountingHeap : NativeFreeablePlacement {

  val freed = mutableListOf<NativePtr>()
  val freeCount = AtomicInt(0)
  var lastAllocated: NativePtr = NativePtr.NULL
    private set

  override fun alloc(size: Long, align: Int): NativePointed =
    nativeHeap.alloc(size, align).also { lastAllocated = it.rawPtr }

  override fun free(mem: NativePtr) {
    freed += mem
    nativeHeap.free(mem)
    val _ = freeCount.incrementAndGet()
  }
}
