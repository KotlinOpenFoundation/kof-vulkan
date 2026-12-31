package io.github.kotlinopenfoundation.vulkan.wrapper.functions

/** Whether [vkAcquireNextImageKHR] or [vkAcquireNextImage2KHR] returned an image. */
sealed interface VulkanAcquireNextImageResult {

  /**
   * The application owns the image, but must not use it before the semaphore or the fence of the call is signaled.
   *
   * @param imageIndex The index in the list that [vkGetSwapchainImagesKHR] returns.
   * @param isSuboptimal Whether the swapchain does not match the surface exactly anymore.
   * The image can still be presented, but the swapchain should be replaced.
   */
  data class Acquired(val imageIndex: UInt, val isSuboptimal: Boolean) : VulkanAcquireNextImageResult

  /**
   * The surface has changed, e.g. its size, so the swapchain has to be replaced.
   * The semaphore and the fence are not signaled.
   */
  data object OutOfDate : VulkanAcquireNextImageResult

  /** No image became available before the timeout; the semaphore and the fence are not signaled. */
  data object Timeout : VulkanAcquireNextImageResult

  /**
   * No image is available, and the timeout is zero; some drivers also return it instead of [Timeout].
   * The semaphore and the fence are not signaled.
   */
  data object NotReady : VulkanAcquireNextImageResult
}
