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

internal actual val vulkanLibraryName: String
  get() = if (Platform.osFamily == OsFamily.MACOSX) "libvulkan.1.dylib" else "libvulkan.so.1"

internal actual fun libraryFunction(libraryName: String, functionName: String): COpaquePointer {
  val library = dlopen(libraryName, RTLD_NOW or RTLD_LOCAL)
    ?: throw VulkanLoaderNotFoundException("Cannot load $libraryName: ${dlerror()?.toKString()}")

  return dlsym(library, functionName)
    ?: throw VulkanLoaderNotFoundException("$libraryName has no function $functionName")
}
