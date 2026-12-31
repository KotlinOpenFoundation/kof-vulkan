@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetInstanceProcAddr
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkVoidFunction
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionSource
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanGlobalFunctions
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeString
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke
import kotlinx.cinterop.reinterpret

/**
 * The Vulkan loader, which finds the drivers of the system.
 * It replaces the handle for the functions that are called before there is an instance.
 *
 * @param vkGetInstanceProcAddr The function that finds all others, e.g. `glfwGetInstanceProcAddress`.
 * It has to stay valid as long as the instances created with this loader.
 */
class VulkanLoader @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val vkGetInstanceProcAddr: PFN_vkGetInstanceProcAddr,
) {

  @VulkanModuleApi
  val functions: VulkanGlobalFunctions by lazy { VulkanGlobalFunctions(functionSource) }

  // there is no version to ask for yet, so only the address tells whether an old loader has a function
  private val functionSource = VulkanFunctionSource(
    "VulkanLoader",
    VulkanGlobalFunctions.variantsByFunction,
    isAvailable = { true },
    addressOf = { functionAddress(it.name) },
  )

  /**
   * Returns whether the loader has the function of the Vulkan core with this name.
   * Only `vkEnumerateInstanceVersion` can be missing, in loaders for Vulkan 1.0.
   */
  fun supportsFunction(functionName: String): Boolean = functionSource.find(functionName) != null

  private fun functionAddress(functionName: String): PFN_vkVoidFunction? = withScratchBuffer { scratch ->
    vkGetInstanceProcAddr(null, scratch.writeString(functionName))
  }

  companion object {

    /**
     * Opens the Vulkan loader of the system, which stays loaded until the process ends.
     *
     * On macOS it is also found in `/usr/local/lib`, where the system-wide installation of the Vulkan SDK puts it,
     * and in the directory of Homebrew.
     * For other locations, e.g. in an application bundle, pass `vkGetInstanceProcAddr` to the constructor.
     *
     * @throws VulkanLoaderNotFoundException if the system has no Vulkan loader.
     */
    fun open(): VulkanLoader =
      VulkanLoader(libraryFunction(vulkanLibraryNames, "vkGetInstanceProcAddr").reinterpret())
  }
}
