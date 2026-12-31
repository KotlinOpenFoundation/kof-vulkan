@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.convert
import platform.windows.GetLastError
import platform.windows.GetProcAddress
import platform.windows.LOAD_LIBRARY_SEARCH_SYSTEM32
import platform.windows.LoadLibraryExW

internal actual val vulkanLibraryNames: List<String> get() = listOf("vulkan-1.dll")

internal actual fun libraryFunction(libraryNames: List<String>, functionName: String): COpaquePointer {
  val names = libraryNames.joinToString(" or ")
  // only from the system directory, as a DLL next to the application could be planted
  val library = libraryNames.firstNotNullOfOrNull { LoadLibraryExW(it, null, LOAD_LIBRARY_SEARCH_SYSTEM32.convert()) }
    ?: throw VulkanLoaderNotFoundException("Cannot load $names, Windows error ${GetLastError()}")

  return GetProcAddress(library, functionName)
    ?: throw VulkanLoaderNotFoundException("$names has no function $functionName")
}
