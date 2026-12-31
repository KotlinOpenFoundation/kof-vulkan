@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.NativeFreeablePlacement
import kotlinx.cinterop.NativePlacement
import kotlinx.cinterop.NativePointed
import kotlinx.cinterop.NativePtr
import kotlinx.cinterop.convert
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.interpretOpaquePointed
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import platform.posix.memset
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.ref.createCleaner

private const val DEFAULT_CAPACITY = 64L * 1024

/** The alignment of the buffer itself, which no C type of Vulkan exceeds. */
private const val MAX_ALIGNMENT = 16

/**
 * Native memory for the parameters of Vulkan calls, see [withScratchBuffer].
 *
 * Memory is taken one after the other and released in reverse order, which is faster than the native heap.
 * What does not fit into the buffer is allocated on the [heap].
 * A buffer must only be used by one thread.
 */
@VulkanModuleApi
class ScratchBuffer internal constructor(
  private val capacity: Long = DEFAULT_CAPACITY,
  private val heap: NativeFreeablePlacement = nativeHeap,
) : NativePlacement {

  private val memory: NativePtr = heap.alloc(capacity, MAX_ALIGNMENT).rawPtr

  // frees the memory when the buffer is garbage collected, i.e. after its thread ended
  @Suppress("unused")
  private val cleaner = createCleaner(HeapMemory(memory, heap)) { it.heap.free(it.pointer) }

  private val heapAllocations = ArrayList<NativePtr>()

  private val usedStructs = ArrayList<CPointer<VkBaseOutStructure>>()

  private val resources = ArrayList<AutoCloseable>()

  @PublishedApi
  internal var usedSize: Long = 0
    private set

  @PublishedApi
  internal val heapAllocationCount: Int get() = heapAllocations.size

  @PublishedApi
  internal val usedStructCount: Int get() = usedStructs.size

  /** The number of resources of the current call and those around it, see [closeAfterCall]. */
  val resourceCount: Int get() = resources.size

  /** Returns zeroed memory, which is valid until the [withScratchBuffer] call around it returns. */
  override fun alloc(size: Long, align: Int): NativePointed {
    require(size >= 0) { "The size $size is negative" }
    require(align in 1..MAX_ALIGNMENT) { "The alignment $align is not between 1 and $MAX_ALIGNMENT" }

    val start = (usedSize + align - 1) / align * align
    val pointer = if (size <= capacity - start) {
      usedSize = start + size
      memory + start
    } else {
      heap.alloc(size, align).rawPtr.also(heapAllocations::add)
    }
    memset(interpretCPointer<ByteVar>(pointer), 0, size.convert())
    return interpretOpaquePointed(pointer)
  }

  /**
   * Prepares a [struct] of the application for being linked in a chain, which changes its `pNext`.
   * It is `null` before that and when the call returned, as it could point to memory of this buffer.
   *
   * Fails if it was already used in the current call or in one around it, as this would change the other chain.
   */
  fun useOnce(struct: CPointer<VkBaseOutStructure>) {
    require(struct !in usedStructs) {
      "The raw struct at $struct is needed twice in a call, but can only be in one chain"
    }
    struct.pointed.pNext = null
    usedStructs += struct
  }

  /**
   * Closes the [resource] when the current call returns, unless [takeResources] is called before.
   * It must not throw when it is closed, as other resources would stay open.
   */
  fun closeAfterCall(resource: AutoCloseable) {
    resources += resource
  }

  /** Returns the resources added since [resourceCount] had this value, which the caller has to close. */
  fun takeResources(resourceCount: Int): List<AutoCloseable> {
    val added = resources.subList(resourceCount, resources.size)
    return added.toList().also { added.clear() }
  }

  /** Releases everything taken since the counts and [usedSize] had these values. */
  @PublishedApi
  internal fun releaseTo(usedSize: Long, heapAllocationCount: Int, usedStructCount: Int, resourceCount: Int) {
    // before any memory is freed, as it can contain the structs
    while (usedStructs.size > usedStructCount) {
      usedStructs.removeAt(usedStructs.lastIndex).pointed.pNext = null
    }
    this.usedSize = usedSize
    while (heapAllocations.size > heapAllocationCount) {
      heap.free(heapAllocations.removeAt(heapAllocations.lastIndex))
    }
    while (resources.size > resourceCount) {
      resources.removeAt(resources.lastIndex).close()
    }
  }
}

private class HeapMemory(val pointer: NativePtr, val heap: NativeFreeablePlacement)

/**
 * Runs [block] with the scratch buffer of the current thread and releases the memory that it took, also if it throws.
 * Calls can be nested: the memory of the outer call stays intact.
 *
 * The memory must not be used after [block] returned, or by functions that keep it, such as deferred operations.
 */
// crossinline prevents suspending calls in the block: it could resume on another thread, which corrupts both buffers
@VulkanModuleApi
inline fun <T> withScratchBuffer(crossinline block: (ScratchBuffer) -> T): T {
  val scratchBuffer = threadScratchBuffer
  val usedSize = scratchBuffer.usedSize
  val heapAllocationCount = scratchBuffer.heapAllocationCount
  val usedStructCount = scratchBuffer.usedStructCount
  val resourceCount = scratchBuffer.resourceCount
  try {
    return block(scratchBuffer)
  } finally {
    scratchBuffer.releaseTo(usedSize, heapAllocationCount, usedStructCount, resourceCount)
  }
}
