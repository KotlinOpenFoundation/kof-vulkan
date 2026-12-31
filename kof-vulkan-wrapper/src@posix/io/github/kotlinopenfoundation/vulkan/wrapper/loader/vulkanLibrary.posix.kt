@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.RTLD_LOCAL
import platform.posix.RTLD_NOW
import platform.posix.dlerror
import platform.posix.dlopen
import platform.posix.dlsym
import kotlin.experimental.ExperimentalNativeApi

// macOS does not search the directories in which the Vulkan SDK and Homebrew install the loader
private val macosLibraryNames =
  listOf("libvulkan.1.dylib", "/usr/local/lib/libvulkan.1.dylib", "/opt/homebrew/lib/libvulkan.1.dylib")

internal actual val vulkanLibraryNames: List<String>
  get() = if (Platform.osFamily == OsFamily.MACOSX) macosLibraryNames else listOf("libvulkan.so.1")

internal actual fun libraryFunction(libraryNames: List<String>, functionName: String): COpaquePointer {
  val names = libraryNames.joinToString(" or ")
  val library = libraryNames.firstNotNullOfOrNull { dlopen(it, RTLD_NOW or RTLD_LOCAL) }
    ?: throw VulkanLoaderNotFoundException("Cannot load $names: ${dlerror()?.toKString()}")

  return dlsym(library, functionName)
    ?: throw VulkanLoaderNotFoundException("$names has no function $functionName")
}
