@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkVoidFunction
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.LoadedFunctionTables
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionSource
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionTable
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanFunctionVariant
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.VulkanInstanceFunctions
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.coreVersionNames
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeString
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke
import kotlinx.cinterop.toLong

/**
 * Handle of a [VkInstance](https://registry.khronos.org/vulkan/specs/latest/man/html/VkInstance.html).
 *
 * Two handles are equal if they have the same [nativePointer].
 * It must not be used after the instance was destroyed.
 *
 * @param nativePointer The Vulkan handle, for use with the C bindings and other libraries.
 * @param loader The loader that created this instance.
 * @param apiVersion The Vulkan version that was requested in `VulkanApplicationInfo`; zero means Vulkan 1.0.
 * @param enabledExtensions The names of the extensions that were enabled for this instance.
 */
class VulkanInstanceHandle @VulkanNativeInterop constructor(
  @property:VulkanNativeInterop val nativePointer: VkInstance,
  val loader: VulkanLoader,
  apiVersion: VulkanApiVersion,
  enabledExtensions: Collection<String>,
) : VulkanObject {

  /** The Vulkan version that was requested, which physical devices do not have to support. */
  val apiVersion: VulkanApiVersion = maxOf(apiVersion, VulkanApiVersion.V1_0)

  val enabledExtensions: Set<String> = enabledExtensions.toSet()

  @VulkanModuleApi
  val functions: VulkanInstanceFunctions by lazy { VulkanInstanceFunctions(functionSource) }

  private val functionSource: VulkanFunctionSource by lazy { sourceOf(VulkanInstanceFunctions.variantsByFunction) }

  private val moduleFunctions = LoadedFunctionTables(::sourceOf)

  private fun sourceOf(variantsByFunction: Map<String, List<VulkanFunctionVariant>>): VulkanFunctionSource {
    val available = coreVersionNames(apiVersion) + enabledExtensions
    return VulkanFunctionSource("VkInstance", variantsByFunction, available::contains) { functionAddress(it.name) }
  }

  /** Returns the functions of an extension module, which are loaded at the first call. */
  @VulkanModuleApi
  fun <T : Any> functionsOf(table: VulkanFunctionTable<T>): T = moduleFunctions.functionsOf(table)

  override val objectType: VulkanObjectType get() = VulkanObjectType.Instance

  @VulkanNativeInterop
  override val objectHandle: ULong get() = nativePointer.toLong().toULong()

  /**
   * Returns whether the function of the Vulkan core with this name can be called with this instance.
   * Functions that are not part of the requested Vulkan version can come from an enabled extension.
   * Functions of the modules for extensions are available if their extension is in [enabledExtensions].
   */
  fun supportsFunction(functionName: String): Boolean = functionSource.find(functionName) != null

  /** Returns the address of any function except those of the loader, also if it must not be called. */
  internal fun functionAddress(functionName: String): PFN_vkVoidFunction? = withScratchBuffer { scratch ->
    loader.vkGetInstanceProcAddr(nativePointer, scratch.writeString(functionName))
  }

  override fun equals(other: Any?): Boolean =
    other is VulkanInstanceHandle && other.nativePointer == nativePointer

  override fun hashCode(): Int = nativePointer.hashCode()

  override fun toString(): String = "VulkanInstanceHandle(nativePointer=$nativePointer)"
}
