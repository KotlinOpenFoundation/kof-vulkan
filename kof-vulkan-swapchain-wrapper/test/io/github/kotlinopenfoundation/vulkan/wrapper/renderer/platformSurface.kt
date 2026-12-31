@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.VkSurfaceKHRVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_SURFACE_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroySurfaceKHR
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanSurfaceHandle
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import kotlin.test.assertEquals

/** The extensions of an instance for [withSurface]. */
internal val surfaceExtensions: List<String> get() = listOf(VK_KHR_SURFACE_EXTENSION_NAME, platformSurfaceExtension)

internal expect val platformSurfaceExtension: String

/** Runs the [test] with a surface that nobody sees. */
internal fun withSurface(instance: VulkanInstanceHandle, test: (VulkanSurfaceHandle) -> Unit) =
  withPlatformSurface(instance) { surface ->
    try {
      test(surface)
    } finally {
      vkDestroySurfaceKHR(instance, surface)
    }
  }

/** Runs the [test] with a surface that it has to destroy. */
internal expect fun withPlatformSurface(instance: VulkanInstanceHandle, test: (VulkanSurfaceHandle) -> Unit)

/** Calls a function whose parameters are the instance, a struct, an allocator and the surface. */
internal fun createSurface(
  instance: VulkanInstanceHandle,
  functionName: String,
  createInfo: COpaquePointer,
): VulkanSurfaceHandle = memScoped {
  val address = checkNotNull(instance.loader.vkGetInstanceProcAddr(instance.nativePointer, functionName.cstr.ptr)) {
    "The driver has no function $functionName"
  }
  val surface = alloc<VkSurfaceKHRVar>()
  assertEquals(
    VK_SUCCESS,
    address.reinterpret<CreateSurface>()(instance.nativePointer, createInfo, null, surface.ptr),
  )
  VulkanSurfaceHandle(checkNotNull(surface.value))
}

private typealias CreateSurface =
  CFunction<(VkInstance?, COpaquePointer?, COpaquePointer?, CPointer<VkSurfaceKHRVar>?) -> Int>
