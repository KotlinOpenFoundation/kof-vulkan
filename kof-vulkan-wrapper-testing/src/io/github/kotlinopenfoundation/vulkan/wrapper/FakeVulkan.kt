@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkEnumerateDeviceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetDeviceProcAddr
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkVoidFunction
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkExtensionProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toKString
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value

/** The distance between the addresses of functions, as real ones are aligned, too. */
private const val ADDRESS_ALIGNMENT = 16L

/**
 * A Vulkan loader with a driver that has the functions of every version and extension, as real drivers can have too.
 * Except for [callableFunctions] and those that the wrapper calls to load other functions,
 * they only have an address and cannot be called.
 *
 * C functions cannot have a state of their own, so there is only one, which each test has to [reset].
 */
object FakeVulkan {

  var deviceVersion = VulkanApiVersion.V1_4
  var deviceExtensions = emptyList<String>()
  var missingFunctions = emptySet<String>()

  /** Functions that only the instance returns, as in old loaders. */
  var functionsMissingForDevices = emptySet<String>()

  /** Functions of a test by their names; each has to have the parameters of the Vulkan function. */
  var callableFunctions = emptyMap<String, CPointer<*>>()

  /** The result of the next calls that enumerate extensions; the last one is repeated. */
  var enumerationResults = listOf(VK_SUCCESS)

  /** The names of the functions that were loaded without an instance, for an instance and for a device. */
  val globalNames = mutableListOf<String>()
  val instanceNames = mutableListOf<String>()
  val deviceNames = mutableListOf<String>()

  var enumerationCount = 0

  val loader = VulkanLoader(staticCFunction { instance, name -> instanceFunction(instance, name) })

  fun reset() {
    deviceVersion = VulkanApiVersion.V1_4
    deviceExtensions = emptyList()
    missingFunctions = emptySet()
    functionsMissingForDevices = emptySet()
    callableFunctions = emptyMap()
    enumerationResults = listOf(VK_SUCCESS)
    listOf(globalNames, instanceNames, deviceNames).forEach { it.clear() }
    enumerationCount = 0
  }

  /** Returns the name of the function that was loaded with the address [function]. */
  fun nameOf(function: CPointer<*>?): String? = addressesByName.entries.find { it.value == function?.toLong() }?.key

  fun addressOf(name: String): PFN_vkVoidFunction? {
    if (name in missingFunctions) return null
    callableFunctions[name]?.let { return it.reinterpret() }

    return when (name) {
      "vkGetDeviceProcAddr" -> getDeviceProcAddr.reinterpret()
      "vkGetPhysicalDeviceProperties" -> getProperties.reinterpret()
      "vkEnumerateDeviceExtensionProperties" -> enumerateExtensions.reinterpret()
      else -> addressesByName.getOrPut(name) { (addressesByName.size + 1) * ADDRESS_ALIGNMENT }.toCPointer()
    }
  }
}

private val addressesByName = mutableMapOf<String, Long>()

private fun instanceFunction(instance: VkInstance?, name: CPointer<ByteVar>?): PFN_vkVoidFunction? {
  val functionName = checkNotNull(name).toKString()
  (if (instance == null) FakeVulkan.globalNames else FakeVulkan.instanceNames) += functionName
  return FakeVulkan.addressOf(functionName)
}

private val getDeviceProcAddr: PFN_vkGetDeviceProcAddr = staticCFunction { _, name ->
  val functionName = checkNotNull(name).toKString()
  FakeVulkan.deviceNames += functionName
  if (functionName in FakeVulkan.functionsMissingForDevices) null else FakeVulkan.addressOf(functionName)
}

private val getProperties: PFN_vkGetPhysicalDeviceProperties = staticCFunction { _, properties ->
  checkNotNull(properties).pointed.apiVersion = FakeVulkan.deviceVersion.vulkanValue
}

private val enumerateExtensions: PFN_vkEnumerateDeviceExtensionProperties = staticCFunction { _, _, count, properties ->
  fillExtensions(checkNotNull(count), properties)
}

private fun fillExtensions(count: CPointer<UIntVar>, properties: CPointer<VkExtensionProperties>?): Int {
  val extensions = FakeVulkan.deviceExtensions
  if (properties == null) {
    count.pointed.value = extensions.size.toUInt()
    return VK_SUCCESS
  }

  extensions.forEachIndexed { index, extension ->
    extension.encodeToByteArray().forEachIndexed { position, byte -> properties[index].extensionName[position] = byte }
  }
  val results = FakeVulkan.enumerationResults
  return results[minOf(FakeVulkan.enumerationCount++, results.lastIndex)]
}

/** For [FakeVulkan.enumerationResults]: the number of extensions grew between the calls. */
const val INCOMPLETE: Int = VK_INCOMPLETE
