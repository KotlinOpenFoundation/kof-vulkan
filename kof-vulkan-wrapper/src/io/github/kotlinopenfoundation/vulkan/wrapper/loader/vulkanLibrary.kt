@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi

/** The file names or paths of the Vulkan loader, in the order in which they are tried. */
internal expect val vulkanLibraryNames: List<String>

/**
 * Loads the first of the libraries that can be loaded, and returns the address of one of its functions.
 * The library is never unloaded, as handles and threads of the driver can still use it.
 *
 * @throws VulkanLoaderNotFoundException if none of the libraries can be loaded,
 * or if the library does not have the function.
 */
internal expect fun libraryFunction(libraryNames: List<String>, functionName: String): COpaquePointer
