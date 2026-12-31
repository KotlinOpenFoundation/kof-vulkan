@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)
@file:MustUseReturnValues

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstanceVar
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceResources
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

/**
 * The Vulkan function `vkEnumerateInstanceVersion`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkEnumerateInstanceVersion.html).
 *
 * Returns Vulkan 1.0 for a loader without this function, which only loaders of that version do not have.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory]
 * @since Vulkan 1.1
 */
fun vkEnumerateInstanceVersion(
  loader: VulkanLoader,
): VulkanApiVersion {
  val function = loader.functions.vkEnumerateInstanceVersion ?: return VulkanApiVersion.V1_0
  return withScratchBuffer { scratch ->
    val nativeVersion = scratch.alloc<UIntVar>()
    checkResult("vkEnumerateInstanceVersion", function(nativeVersion.ptr))
    VulkanApiVersion(nativeVersion.value)
  }
}

/**
 * The Vulkan function `vkCreateInstance`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkCreateInstance.html).
 *
 * The version and the extensions in [createInfo] decide which functions can be called with the instance.
 * Without `VulkanApplicationInfo` the version is Vulkan 1.0.
 *
 * @throws VulkanException with [VulkanResult.ErrorOutOfHostMemory], [VulkanResult.ErrorOutOfDeviceMemory],
 * [VulkanResult.ErrorInitializationFailed], [VulkanResult.ErrorLayerNotPresent],
 * [VulkanResult.ErrorExtensionNotPresent] or [VulkanResult.ErrorIncompatibleDriver]
 * @since Vulkan 1.0
 */
fun vkCreateInstance(
  loader: VulkanLoader,
  createInfo: VulkanInstanceCreateInfo,
): VulkanInstanceHandle {
  val functions = loader.functions
  val function = functions.vkCreateInstance ?: functions.source.notAvailable("vkCreateInstance")
  return withScratchBuffer { scratch ->
    val resourceCount = scratch.resourceCount
    val nativeCreateInfo = scratch.writeVariable<VkInstanceCreateInfo> { createInfo.writeTo(it, scratch) }
    val nativeInstance = scratch.alloc<VkInstanceVar>()
    checkResult("vkCreateInstance", function(nativeCreateInfo, null, nativeInstance.ptr))
    val instance = VulkanInstanceHandle(
      checkNotNull(nativeInstance.value) { "vkCreateInstance returned no instance" },
      loader,
      createInfo.applicationInfo?.apiVersion ?: VulkanApiVersion.V1_0,
      createInfo.enabledExtensionNames,
    )
    // Vulkan can use what is in the chain until the instance is destroyed
    VulkanInstanceResources.add(instance, instance, scratch.takeResources(resourceCount))
    instance
  }
}

/**
 * The Vulkan function `vkDestroyInstance`.
 * See its [reference](https://registry.khronos.org/vulkan/specs/latest/man/html/vkDestroyInstance.html).
 *
 * Other threads must not use at the same time:
 * - `instance`
 * - all `VkPhysicalDevice` objects enumerated from `instance`
 *
 * @since Vulkan 1.0
 */
fun vkDestroyInstance(
  instance: VulkanInstanceHandle,
) {
  val functions = instance.functions
  val function = functions.vkDestroyInstance ?: functions.source.notAvailable("vkDestroyInstance")
  val resources = VulkanInstanceResources.remove(instance, instance)
  function(instance.nativePointer, null)
  resources.forEach { it.close() }
}
