@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_WIN32_SURFACE_CREATE_INFO_KHR
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSurfaceHandle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.toLong
import kotlinx.cinterop.usePinned
import platform.windows.CreateWindowExW
import platform.windows.DestroyWindow
import platform.windows.GetLastError
import platform.windows.GetModuleHandleW
import platform.windows.WS_POPUP
import kotlin.test.assertTrue

private const val WINDOW_SIZE = 256

internal actual val platformSurfaceExtension: String get() = "VK_KHR_win32_surface"

internal actual fun withPlatformSurface(instance: VulkanInstanceHandle, test: (VulkanSurfaceHandle) -> Unit) {
  val module = GetModuleHandleW(null)
  // a popup has no border, whose minimum size would enlarge the window; it stays hidden
  val window = checkNotNull(
    CreateWindowExW(0u, "STATIC", null, WS_POPUP, 0, 0, WINDOW_SIZE, WINDOW_SIZE, null, null, module, null),
  ) { "Cannot create a window, Windows error ${GetLastError()}" }
  try {
    // VkWin32SurfaceCreateInfoKHR, which the bindings do not have: sType, pNext, flags, hinstance and hwnd
    val createInfo = longArrayOf(
      VK_STRUCTURE_TYPE_WIN32_SURFACE_CREATE_INFO_KHR.toLong(),
      0L,
      0L,
      module.toLong(),
      window.toLong(),
    )
    test(createInfo.usePinned { createSurface(instance, "vkCreateWin32SurfaceKHR", it.addressOf(0)) })
  } finally {
    assertTrue(DestroyWindow(window) != 0)
  }
}
