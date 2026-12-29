@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetDeviceProcAddr
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanDeviceFunctions
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionSource
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.coreVersionNames
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.deviceFunctionVariants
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

  private val functionSource: VulkanFunctionSource by lazy {
    val instance = physicalDevice.instance
    val available =
      coreVersionNames(physicalDevice.apiVersion) + instance.enabledExtensions + this.enabledExtensions
    val address = instance.functionAddress("vkGetDeviceProcAddr")
    val vkGetDeviceProcAddr: PFN_vkGetDeviceProcAddr =
      checkNotNull(address) { "$instance has no function vkGetDeviceProcAddr" }.reinterpret()

    VulkanFunctionSource("VkDevice", deviceFunctionVariants, available::contains) { functionName ->
      withScratchBuffer { vkGetDeviceProcAddr(nativePointer, it.writeString(functionName)) }
    }
  }

  override val objectType: VulkanObjectType get() = VulkanObjectType.Device

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  /**
   * Returns whether the function of the Vulkan core with this name can be called with this device,
   * its queues or command buffers.
   * Functions that are not part of the requested Vulkan version can come from an enabled extension.
   */
  fun supportsFunction(functionName: String): Boolean = functionSource.find(functionName) != null

  override fun equals(other: Any?): Boolean =
    other is VulkanDeviceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanDeviceHandle(nativePointer=$nativePointer)"
}
