@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi

/** The file name of the Vulkan loader. */
internal expect val vulkanLibraryName: String

/**
 * Loads the library and returns the address of one of its functions.
 * The library is never unloaded, as handles and threads of the driver can still use it.
 *
 * @throws VulkanLoaderNotFoundException if the system does not have the library, or if it does not have the function.
 */
internal expect fun libraryFunction(libraryName: String, functionName: String): COpaquePointer
