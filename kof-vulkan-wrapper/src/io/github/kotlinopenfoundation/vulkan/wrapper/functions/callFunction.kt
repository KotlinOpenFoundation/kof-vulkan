@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.cinterop.VkResult
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CVariable
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/** Throws a [VulkanException] if the [result] of the function is an error, which all negative numbers are. */
@VulkanModuleApi
fun checkResult(functionName: String, result: VkResult) {
  if (result < 0) throw VulkanException(functionName, VulkanResult(result))
}

/**
 * Returns a list whose size Vulkan returns in a first [call] without elements, and which it fills in a second one.
 * Both are repeated if the list grew between them.
 *
 * @param prepare Prepares a zeroed element for being filled by Vulkan.
 */
@VulkanModuleApi
inline fun <reified N : CVariable, T> enumerate(
  functionName: String,
  crossinline call: (count: CPointer<UIntVar>, elements: CPointer<N>?) -> VkResult,
  crossinline prepare: (element: N, scratch: ScratchBuffer) -> Unit = { _, _ -> },
  crossinline read: (element: N) -> T,
): List<T> {
  while (true) {
    val elements = withScratchBuffer { scratch ->
      val count = scratch.alloc<UIntVar>()
      checkResult(functionName, call(count.ptr, null))
      if (count.value == 0u) return@withScratchBuffer emptyList()

      val array = scratch.allocArray<N>(count.value.toInt())
      for (index in 0 until count.value.toInt()) {
        prepare(array[index], scratch)
      }
      val result = call(count.ptr, array)
      checkResult(functionName, result)

      if (result == VK_INCOMPLETE) null else List(count.value.toInt()) { read(array[it]) }
    }
    if (elements != null) return elements
  }
}
