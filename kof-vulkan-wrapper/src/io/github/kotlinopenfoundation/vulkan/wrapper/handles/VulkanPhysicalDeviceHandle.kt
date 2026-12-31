@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.LoadedFunctionTables
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionSource
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionTable
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionVariant
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanPhysicalDeviceFunctions
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.coreVersionNames
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.physicalDeviceFunctionVariants
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkPhysicalDevice](https://registry.khronos.org/vulkan/specs/latest/man/html/VkPhysicalDevice.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after its instance was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param instance The instance that returned this physical device.
 */
class VulkanPhysicalDeviceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkPhysicalDevice,
  val instance: VulkanInstanceHandle,
) : VulkanObject {

  /** The lower one of the version that this device supports and the one that was requested for the instance. */
  val apiVersion: VulkanApiVersion by lazy { minOf(instance.apiVersion, readSupportedVersion(nativePointer, instance)) }

  @VulkanModuleApi
  val functions: VulkanPhysicalDeviceFunctions by lazy { VulkanPhysicalDeviceFunctions(functionSource) }

  private val functionSource: VulkanFunctionSource by lazy { functionSourceOf(physicalDeviceFunctionVariants) }

  private val moduleFunctions = LoadedFunctionTables(::functionSourceOf)

  private fun functionSourceOf(variantsByFunction: Map<String, List<VulkanFunctionVariant>>): VulkanFunctionSource {
    val available = coreVersionNames(apiVersion) + instance.enabledExtensions
    return VulkanFunctionSource(
      "VkPhysicalDevice",
      variantsByFunction,
      isAvailable = { it in available || it in supportedExtensions },
      addressOf = { instance.functionAddress(it.name) },
    )
  }

  /** Returns the functions of an extension module, which are loaded at the first call. */
  @VulkanModuleApi
  fun <T : Any> functionsOf(table: VulkanFunctionTable<T>): T = moduleFunctions.functionsOf(table)

  // extensions of a device cannot be enabled before there is a device, so it is enough that they are supported
  private val supportedExtensions: Set<String> by lazy { readSupportedExtensions(nativePointer, instance) }

  override val objectType: VulkanObjectType get() = VulkanObjectType.PhysicalDevice

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  /**
   * Returns whether the function of the Vulkan core with this name can be called with this physical device.
   * Functions that are not part of the requested Vulkan version can come from an enabled extension,
   * or from an extension that this physical device supports.
   */
  fun supportsFunction(functionName: String): Boolean = functionSource.find(functionName) != null

  override fun equals(other: Any?): Boolean =
    other is VulkanPhysicalDeviceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanPhysicalDeviceHandle(nativePointer=$nativePointer)"
}
