@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.convert
import platform.windows.GetLastError
import platform.windows.GetProcAddress
import platform.windows.LOAD_LIBRARY_SEARCH_SYSTEM32
import platform.windows.LoadLibraryExW

internal actual val vulkanLibraryName: String get() = "vulkan-1.dll"

internal actual fun libraryFunction(libraryName: String, functionName: String): COpaquePointer {
  // only from the system directory, as a DLL next to the application could be planted
  val library = LoadLibraryExW(libraryName, null, LOAD_LIBRARY_SEARCH_SYSTEM32.convert())
    ?: throw VulkanLoaderNotFoundException("Cannot load $libraryName, Windows error ${GetLastError()}")

  return GetProcAddress(library, functionName)
    ?: throw VulkanLoaderNotFoundException("$libraryName has no function $functionName")
}
