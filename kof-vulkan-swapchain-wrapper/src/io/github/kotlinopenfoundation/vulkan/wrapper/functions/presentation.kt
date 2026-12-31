@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkPresentInfoKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VkResultVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorOutOfDate
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorSurfaceLost
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.Suboptimal
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanQueueHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.allocateList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.readList
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPresentInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr

/**
 * The Vulkan function `vkQueuePresentKHR`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkQueuePresentKHR.html).
 *
 * Other threads must not use at the same time:
 * - `queue`
 * - the semaphores and swapchains in `presentInfo`
 *
 * @return The result for each swapchain in the order of [presentInfo]: [VulkanResult.Success],
 * [VulkanResult.Suboptimal], or an error of only this swapchain, such as [VulkanResult.ErrorOutOfDate]
 * or [VulkanResult.ErrorSurfaceLost].
 * @throws VulkanException with [VulkanResult.ErrorDeviceLost], [VulkanResult.ErrorOutOfHostMemory]
 * or [VulkanResult.ErrorOutOfDeviceMemory], also if only one swapchain has this error;
 * the others may have been presented nevertheless
 * @since `VK_KHR_swapchain`
 */
fun vkQueuePresentKHR(queue: VulkanQueueHandle, presentInfo: VulkanPresentInfo): List<VulkanResult> {
  val functions = queue.device.functionsOf(VulkanSwapchainDeviceFunctions)
  val function = functions.vkQueuePresentKHR ?: functions.source.notAvailable("vkQueuePresentKHR")
  return withScratchBuffer { scratch ->
    val nativePresentInfo = scratch.alloc<VkPresentInfoKHR>()
    presentInfo.writeTo(nativePresentInfo, scratch)
    // the written size, as the list could change meanwhile
    val swapchainCount = nativePresentInfo.swapchainCount
    val nativeResults = scratch.allocateList<VkResultVar>(swapchainCount)
    nativePresentInfo.pResults = nativeResults

    val result = VulkanResult(function(queue.nativePointer, nativePresentInfo.ptr))
    val results = nativeResults.readList(swapchainCount) { array, index -> VulkanResult(array[index]) }
    val callError = generalErrors.firstOrNull { it == result || it in results }
      ?: result.takeIf { it.vulkanValue < 0 && it !in results }
    if (callError != null) throw VulkanException("vkQueuePresentKHR", callError)
    results
  }
}

/**
 * Errors that do not concern a single swapchain, the most severe first.
 * Some drivers only store them there, and return the first result of a swapchain that is not a success.
 */
private val generalErrors =
  listOf(VulkanResult.ErrorDeviceLost, VulkanResult.ErrorOutOfHostMemory, VulkanResult.ErrorOutOfDeviceMemory)
