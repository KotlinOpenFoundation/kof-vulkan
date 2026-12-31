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

// macOS may not search the directories in which the Vulkan SDK (system-wide) and Homebrew install the loader;
// the name alone comes last, as macOS can also search the current directory for it
private val macosLibraryNames =
  listOf("/usr/local/lib/libvulkan.1.dylib", "/opt/homebrew/lib/libvulkan.1.dylib", "libvulkan.1.dylib")

internal actual val vulkanLibraryNames: List<String>
  get() = if (Platform.osFamily == OsFamily.MACOSX) macosLibraryNames else listOf("libvulkan.so.1")

internal actual fun libraryFunction(libraryNames: List<String>, functionName: String): COpaquePointer {
  val names = libraryNames.joinToString(" or ")
  val reasons = mutableListOf<String?>()
  val library = libraryNames.firstNotNullOfOrNull { name ->
    dlopen(name, RTLD_NOW or RTLD_LOCAL).also { if (it == null) reasons += dlerror()?.toKString() }
  } ?: throw VulkanLoaderNotFoundException("Cannot load $names: ${reasons.joinToString("; ")}")

  return dlsym(library, functionName)
    ?: throw VulkanLoaderNotFoundException("$names has no function $functionName")
}
