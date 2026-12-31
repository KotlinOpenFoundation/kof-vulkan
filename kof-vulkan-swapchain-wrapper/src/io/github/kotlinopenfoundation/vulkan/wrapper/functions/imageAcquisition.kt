@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkAcquireNextImageInfoKHR
import io.github.kotlinopenfoundation.vulkan.cinterop.VkResult
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorOutOfDate
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.ErrorSurfaceLost
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.Suboptimal
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanFenceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSemaphoreHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSwapchainHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanAcquireNextImageInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkAcquireNextImageKHR`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkAcquireNextImageKHR.html).
 * It blocks the thread until an image is available or the timeout is over,
 * and canceling a coroutine does not interrupt it.
 *
 * Other threads must not use at the same time:
 * - `swapchain`
 * - `semaphore`
 * - `fence`
 *
 * @param timeout In nanoseconds.
 * @param semaphore Is signaled when the image can be used. It or the [fence] is required.
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory],
 * [VulkanResult.ErrorDeviceLost] or [VulkanResult.ErrorSurfaceLost]
 * @since `VK_KHR_swapchain`
 */
fun vkAcquireNextImageKHR(
  device: VulkanDeviceHandle,
  swapchain: VulkanSwapchainHandle,
  timeout: ULong,
  semaphore: VulkanSemaphoreHandle? = null,
  fence: VulkanFenceHandle? = null,
): VulkanAcquireNextImageResult {
  val functions = device.functionsOf(VulkanSwapchainDeviceFunctions)
  val function = functions.vkAcquireNextImageKHR ?: functions.source.notAvailable("vkAcquireNextImageKHR")
  return withScratchBuffer { scratch ->
    val imageIndex = scratch.alloc<UIntVar>()
    val result = function(
      device.nativePointer,
      swapchain.nativePointer,
      timeout,
      semaphore?.nativePointer,
      fence?.nativePointer,
      imageIndex.ptr,
    )
    acquisitionOf("vkAcquireNextImageKHR", result, imageIndex.value)
  }
}

/**
 * The Vulkan function `vkAcquireNextImage2KHR`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkAcquireNextImage2KHR.html).
 * It blocks the thread until an image is available or the timeout is over,
 * and canceling a coroutine does not interrupt it.
 *
 * Other threads must not use the swapchain, the semaphore and the fence at the same time.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory],
 * [VulkanResult.ErrorDeviceLost] or [VulkanResult.ErrorSurfaceLost]
 * @since `VK_KHR_swapchain` with Vulkan 1.1 or `VK_KHR_device_group`
 */
fun vkAcquireNextImage2KHR(
  device: VulkanDeviceHandle,
  acquireInfo: VulkanAcquireNextImageInfo,
): VulkanAcquireNextImageResult {
  val functions = device.functionsOf(VulkanSwapchainDeviceFunctions)
  val function = functions.vkAcquireNextImage2KHR ?: functions.source.notAvailable("vkAcquireNextImage2KHR")
  return withScratchBuffer { scratch ->
    val nativeAcquireInfo =
      scratch.writeVariable<VkAcquireNextImageInfoKHR> { acquireInfo.writeTo(it, scratch) }
    val imageIndex = scratch.alloc<UIntVar>()
    val result = function(device.nativePointer, nativeAcquireInfo, imageIndex.ptr)
    acquisitionOf("vkAcquireNextImage2KHR", result, imageIndex.value)
  }
}

private fun acquisitionOf(functionName: String, result: VkResult, imageIndex: UInt): VulkanAcquireNextImageResult =
  when (val wrapperResult = VulkanResult(result)) {
    VulkanResult.Success -> VulkanAcquireNextImageResult.Acquired(imageIndex, isSuboptimal = false)
    VulkanResult.Suboptimal -> VulkanAcquireNextImageResult.Acquired(imageIndex, isSuboptimal = true)
    VulkanResult.ErrorOutOfDate -> VulkanAcquireNextImageResult.OutOfDate
    VulkanResult.Timeout -> VulkanAcquireNextImageResult.Timeout
    VulkanResult.NotReady -> VulkanAcquireNextImageResult.NotReady
    // also for unknown results that are no errors, as it is not known whether there is an image
    else -> throw VulkanException(functionName, wrapperResult)
  }
