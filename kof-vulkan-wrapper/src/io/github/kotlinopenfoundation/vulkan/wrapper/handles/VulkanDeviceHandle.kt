@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetDeviceProcAddr
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkVoidFunction
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.LoadedFunctionTables
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanDeviceFunctions
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionSource
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionTable
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionVariant
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.coreVersionNames
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeString
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkDevice](https://registry.khronos.org/vulkan/specs/latest/man/html/VkDevice.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after the device was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param physicalDevice The physical device that this device was created for.
 * @param enabledExtensions The names of the extensions that were enabled for this device.
 */
class VulkanDeviceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkDevice,
  val physicalDevice: VulkanPhysicalDeviceHandle,
  enabledExtensions: Collection<String>,
) : VulkanObject {

  val enabledExtensions: Set<String> = enabledExtensions.toSet()

  /** The functions of this device, its queues and its command buffers. */
  @VulkanModuleApi
  val functions: VulkanDeviceFunctions by lazy { VulkanDeviceFunctions(functionSource) }

  private val functionSource: VulkanFunctionSource by lazy { sourceOf(VulkanDeviceFunctions.variantsByFunction) }

  private val moduleFunctions = LoadedFunctionTables(::sourceOf)

  private val vkGetDeviceProcAddr: PFN_vkGetDeviceProcAddr by lazy {
    val instance = physicalDevice.instance
    val address = instance.functionAddress("vkGetDeviceProcAddr")
    checkNotNull(address) { "$instance has no function vkGetDeviceProcAddr" }.reinterpret()
  }

  private fun sourceOf(variantsByFunction: Map<String, List<VulkanFunctionVariant>>): VulkanFunctionSource {
    val available =
      coreVersionNames(physicalDevice.apiVersion) + physicalDevice.instance.enabledExtensions + enabledExtensions
    return VulkanFunctionSource("VkDevice", variantsByFunction, available::contains, ::functionAddress)
  }

  private fun functionAddress(variant: VulkanFunctionVariant): PFN_vkVoidFunction? {
    val address = withScratchBuffer { vkGetDeviceProcAddr(nativePointer, it.writeString(variant.name)) }
    if (address != null) return address

    // old loaders do not return the functions of instance extensions such as VK_EXT_debug_utils for a device
    val instance = physicalDevice.instance
    val isOfInstanceExtension = variant.requirements.any { it in instance.enabledExtensions }
    return if (isOfInstanceExtension) instance.functionAddress(variant.name) else null
  }

  /** Returns the functions of an extension module, which are loaded at the first call. */
  @VulkanModuleApi
  fun <T : Any> functionsOf(table: VulkanFunctionTable<T>): T = moduleFunctions.functionsOf(table)

  override val objectType: VulkanObjectType get() = VulkanObjectType.Device

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  /**
   * Returns whether the function of the Vulkan core with this name can be called with this device,
   * its queues or command buffers.
   * Functions that are not part of the requested Vulkan version can come from an enabled extension.
   * Functions of the modules for extensions are available if their extension is in [enabledExtensions],
   * or for extensions of instances such as `VK_EXT_debug_utils` in [VulkanInstanceHandle.enabledExtensions].
   * What a few of them need in addition is in their KDoc.
   */
  fun supportsFunction(functionName: String): Boolean = functionSource.find(functionName) != null

  override fun equals(other: Any?): Boolean =
    other is VulkanDeviceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanDeviceHandle(nativePointer=$nativePointer)"
}
