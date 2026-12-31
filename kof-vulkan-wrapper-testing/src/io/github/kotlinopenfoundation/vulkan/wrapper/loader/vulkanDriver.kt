@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_EXT_DEBUG_UTILS_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferLevel
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanInstanceCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPhysicalDeviceType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateCommandBuffers
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBeginCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDebugUtilsMessengerEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDebugUtilsMessengerEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyFence
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEndCommandBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceExtensionProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumerateInstanceLayerProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetDeviceQueue
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetFenceStatus
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetPhysicalDeviceProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkQueueSubmit2
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandPoolHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPhysicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanQueueFamilyIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanApplicationInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferBeginInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferSubmitInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfoExtension
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceQueueCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanFenceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanSubmitInfo2
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform
import kotlin.test.assertEquals

/** Set to fail instead of skipping the tests on a machine without a Vulkan driver. */
private const val REQUIRE_VULKAN = "KOF_REQUIRE_VULKAN"

/** Set to fail instead of running the tests without the validation layers. */
private const val REQUIRE_VALIDATION = "KOF_REQUIRE_VALIDATION"

private const val VALIDATION_LAYER = "VK_LAYER_KHRONOS_validation"

private const val ONE_SECOND = 1_000_000_000uL

/** The only queue family that the devices of the tests use; the first one supports graphics on common drivers. */
val queueFamily: VulkanQueueFamilyIndex get() = VulkanQueueFamilyIndex(0u)

/** Records and submits commands, and waits for them; needs a device with the feature `synchronization2`. */
fun submitCommands(
  device: VulkanDeviceHandle,
  commandPool: VulkanCommandPoolHandle,
  record: (VulkanCommandBufferHandle) -> Unit,
) {
  val allocateInfo = VulkanCommandBufferAllocateInfo(commandPool, VulkanCommandBufferLevel.Primary, 1u)
  val commandBuffer = vkAllocateCommandBuffers(device, allocateInfo).single()
  vkBeginCommandBuffer(commandBuffer, VulkanCommandBufferBeginInfo())
  record(commandBuffer)
  vkEndCommandBuffer(commandBuffer)

  val fence = vkCreateFence(device, VulkanFenceCreateInfo())
  assertEquals(VulkanResult.NotReady, vkGetFenceStatus(device, fence))
  assertEquals(VulkanResult.Timeout, vkWaitForFences(device, listOf(fence), waitAll = true, timeout = 0u))

  val queue = vkGetDeviceQueue(device, queueFamily, queueIndex = 0u)
  val submit = VulkanSubmitInfo2(commandBufferInfos = listOf(VulkanCommandBufferSubmitInfo(commandBuffer)))
  vkQueueSubmit2(queue, listOf(submit), fence)
  assertEquals(VulkanResult.Success, vkWaitForFences(device, listOf(fence), waitAll = true, timeout = ONE_SECOND))
  vkDestroyFence(device, fence)
}

/** Runs the [test] with a device, or skips it if there is none with this version. */
fun withDevice(
  apiVersion: VulkanApiVersion,
  vararg features: VulkanDeviceCreateInfoExtension,
  test: (VulkanDeviceHandle) -> Unit,
) = withInstance(apiVersion) { instance, _ ->
  val physicalDevice = vkEnumeratePhysicalDevices(instance).firstOrNull { it.apiVersion >= apiVersion }
    ?: return@withInstance skip("no physical device for Vulkan $apiVersion")

  val device = createDevice(physicalDevice, *features)
  try {
    test(device)
  } finally {
    vkDestroyDevice(device)
  }
}

fun createDevice(
  physicalDevice: VulkanPhysicalDeviceHandle,
  vararg features: VulkanDeviceCreateInfoExtension,
): VulkanDeviceHandle {
  val queue = VulkanDeviceQueueCreateInfo(queueFamilyIndex = queueFamily, queuePriorities = listOf(1f))
  return vkCreateDevice(
    physicalDevice,
    VulkanDeviceCreateInfo(queueCreateInfos = listOf(queue), next = features.asList()),
  )
}

/**
 * Runs the [test] with the driver of the machine, or skips it if there is none with the [extensions].
 *
 * It fails if the validation layers have warnings or errors, unless the test takes them from the [ValidationMessages].
 */
fun withInstance(
  apiVersion: VulkanApiVersion,
  extensions: List<String> = emptyList(),
  test: (VulkanInstanceHandle, ValidationMessages) -> Unit,
) {
  val loader = try {
    VulkanLoader.open()
  } catch (exception: VulkanLoaderNotFoundException) {
    return skip(exception.message)
  }
  val missing = extensions - vkEnumerateInstanceExtensionProperties(loader).map { it.extensionName }.toSet()
  if (missing.isNotEmpty()) return skip("no instance with the extensions $missing")

  val messages = ValidationMessages()
  val instance = try {
    vkCreateInstance(loader, instanceCreateInfo(loader, apiVersion, extensions, messages))
  } catch (exception: VulkanException) {
    if (exception.result != VulkanResult.ErrorIncompatibleDriver) throw exception
    return skip("no driver for Vulkan $apiVersion")
  }
  try {
    val messenger = vkCreateDebugUtilsMessengerEXT(instance, messages.createInfo)
    test(instance, messages)
    vkDestroyDebugUtilsMessengerEXT(instance, messenger)
  } finally {
    vkDestroyInstance(instance)
  }
  assertEquals(emptyList(), messages.take())
}

private fun instanceCreateInfo(
  loader: VulkanLoader,
  apiVersion: VulkanApiVersion,
  extensions: List<String>,
  messages: ValidationMessages,
): VulkanInstanceCreateInfo {
  val layers = validationLayers(loader)
  check(layers.isNotEmpty() || !isSet(REQUIRE_VALIDATION)) { "$REQUIRE_VALIDATION is set without $VALIDATION_LAYER" }

  // also lists drivers such as MoltenVK, if the loader supports it
  val portability = vkEnumerateInstanceExtensionProperties(loader).map { it.extensionName }
    .filter { it == VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME }
  return VulkanInstanceCreateInfo(
    flags =
      if (portability.isEmpty()) VulkanInstanceCreateFlags.None else VulkanInstanceCreateFlags.EnumeratePortability,
    applicationInfo = VulkanApplicationInfo(apiVersion = apiVersion),
    enabledLayerNames = layers,
    enabledExtensionNames = portability + VK_EXT_DEBUG_UTILS_EXTENSION_NAME + extensions,
    next = listOf(messages.createInfo),
  )
}

/** Whether [withInstance] uses the validation layers. */
fun isValidated(instance: VulkanInstanceHandle): Boolean = validationLayers(instance.loader).isNotEmpty()

/** Whether the driver is probably the software driver of the Windows CI job, whose old version has bugs. */
@OptIn(ExperimentalNativeApi::class)
fun isMesaOnWindows(physicalDevice: VulkanPhysicalDeviceHandle): Boolean =
  Platform.osFamily == OsFamily.WINDOWS &&
    vkGetPhysicalDeviceProperties(physicalDevice).deviceType == VulkanPhysicalDeviceType.Cpu

private fun validationLayers(loader: VulkanLoader): List<String> =
  vkEnumerateInstanceLayerProperties(loader).map { it.layerName }.filter { it == VALIDATION_LAYER }

/** Reports a test that cannot run on this machine, which is a failure if [REQUIRE_VULKAN] is set. */
fun skip(reason: String?) {
  check(!isSet(REQUIRE_VULKAN)) { "$REQUIRE_VULKAN is set, but there is $reason" }
  println("Skipped the test with a Vulkan driver: $reason")
}

/** Whether the environment has the [variable] with any value. */
fun isSet(variable: String): Boolean = !getenv(variable)?.toKString().isNullOrEmpty()
