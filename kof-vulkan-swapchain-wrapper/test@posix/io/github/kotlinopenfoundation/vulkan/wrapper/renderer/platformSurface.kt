@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_EXT_HEADLESS_SURFACE_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_HEADLESS_SURFACE_CREATE_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkHeadlessSurfaceCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSurfaceHandle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr

internal actual val platformSurfaceExtension: String get() = VK_EXT_HEADLESS_SURFACE_EXTENSION_NAME

internal actual fun withPlatformSurface(instance: VulkanInstanceHandle, test: (VulkanSurfaceHandle) -> Unit) {
  val surface = memScoped {
    val createInfo = alloc<VkHeadlessSurfaceCreateInfoEXT>()
    createInfo.sType = VK_STRUCTURE_TYPE_HEADLESS_SURFACE_CREATE_INFO_EXT
    createInfo.pNext = null
    createInfo.flags = 0u
    createSurface(instance, "vkCreateHeadlessSurfaceEXT", createInfo.ptr)
  }
  test(surface)
}
