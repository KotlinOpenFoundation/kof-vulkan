@file:OptIn(ExperimentalForeignApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkAllocateCommandBuffers
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCmdBindVertexBuffers
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCmdSetBlendConstants
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateBuffer
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateDevice
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkEnumerateInstanceVersion
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkEnumeratePhysicalDeviceGroups
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkEnumeratePhysicalDevices
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPhysicalDeviceProperties2
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPhysicalDeviceQueueFamilyProperties2
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetPrivateData
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkSetPrivateData
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkWaitForFences
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_DEVICE_LOST
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_INCOMPATIBLE_DRIVER
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_INITIALIZATION_FAILED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_DEVICE_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_HOST_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_IMAGE_LAYOUT_GENERAL
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_OBJECT_TYPE_BUFFER
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_OBJECT_TYPE_DEVICE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_QUEUE_GLOBAL_PRIORITY_HIGH
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_TIMEOUT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceHostImageCopyProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkQueueFamilyGlobalPriorityProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanCommandBufferLevel
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanImageLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanQueueGlobalPriority
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.commandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.commandPoolHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.fenceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.physicalDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.privateDataSlotHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanApplicationInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBlendConstants
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandBufferAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDependencyInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceHostImageCopyProperties
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanQueueFamilyGlobalPriorityProperties
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.pointed
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toKString
import kotlinx.cinterop.toLong
import kotlinx.cinterop.value
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What the functions of this test were called with; C functions cannot have a state of their own. */
private object Calls {
  var count = 0
  var results = listOf(VK_SUCCESS)
  var texts = emptyList<String>()
  var numbers = emptyList<Number>()

  fun reset() {
    count = 0
    results = listOf(VK_SUCCESS)
    texts = emptyList()
    numbers = emptyList()
  }

  /** Returns the result for this call; the last one is repeated. */
  fun nextResult(): Int = results[minOf(count++, results.lastIndex)]
}

private val createBuffer: PFN_vkCreateBuffer = staticCFunction { device, createInfo, allocator, buffer ->
  val info = checkNotNull(createInfo).pointed
  Calls.numbers = listOf(device.toLong(), info.sType.toLong(), info.size.toLong(), allocator.toLong())
  checkNotNull(buffer).pointed.value = 256L.toCPointer()
  Calls.nextResult()
}

private val waitForFences: PFN_vkWaitForFences = staticCFunction { _, count, fences, waitAll, timeout ->
  val addresses = List(count.toInt()) { checkNotNull(fences)[it].toLong() }
  Calls.numbers = addresses + listOf(waitAll.toLong(), timeout.toLong())
  Calls.nextResult()
}

/** Returns one more device in each call for the elements, as if devices were added meanwhile. */
private val enumerateDevices: PFN_vkEnumeratePhysicalDevices = staticCFunction { _, count, devices ->
  val size = checkNotNull(count).pointed
  if (devices == null) {
    size.value = Calls.count.toUInt() + 1u
    VK_SUCCESS
  } else {
    for (index in 0 until size.value.toInt()) devices[index] = ((index + 1) * 16L).toCPointer()
    Calls.nextResult()
  }
}

private val enumerateNothing: PFN_vkEnumeratePhysicalDevices = staticCFunction { _, count, devices ->
  check(devices == null) { "The function was called for the elements of an empty list" }
  checkNotNull(count).pointed.value = 0u
  VK_SUCCESS
}

private val enumerateGroups: PFN_vkEnumeratePhysicalDeviceGroups = staticCFunction { _, count, groups ->
  checkNotNull(count).pointed.value = 1u
  if (groups != null) {
    Calls.numbers = listOf(groups[0].sType.toLong())
    groups[0].physicalDeviceCount = 1u
    groups[0].physicalDevices[0] = 48L.toCPointer()
  }
  VK_SUCCESS
}

private val allocateCommandBuffers: PFN_vkAllocateCommandBuffers = staticCFunction { _, allocateInfo, buffers ->
  for (index in 0 until checkNotNull(allocateInfo).pointed.commandBufferCount.toInt()) {
    checkNotNull(buffers)[index] = ((index + 1) * 16L).toCPointer()
  }
  VK_SUCCESS
}

/** Returns the sizes of the lists in the first call, and fills them in the second one. */
private val getProperties2: PFN_vkGetPhysicalDeviceProperties2 = staticCFunction { _, properties ->
  Calls.count++
  val native = checkNotNull(properties).pointed
  native.properties.vendorID = 7u
  val copyProperties = checkNotNull(native.pNext).reinterpret<VkPhysicalDeviceHostImageCopyProperties>().pointed
  copyProperties.copySrcLayoutCount = 1u
  copyProperties.pCopySrcLayouts?.set(0, VK_IMAGE_LAYOUT_GENERAL)
}

private val getQueueFamilies: PFN_vkGetPhysicalDeviceQueueFamilyProperties2 = staticCFunction { _, count, families ->
  checkNotNull(count).pointed.value = 2u
  if (families != null) {
    for (index in 0..1) {
      val priorities = checkNotNull(families[index].pNext).reinterpret<VkQueueFamilyGlobalPriorityProperties>().pointed
      families[index].queueFamilyProperties.queueCount = index.toUInt() + 1u
      priorities.priorityCount = 1u
      priorities.priorities[0] = VK_QUEUE_GLOBAL_PRIORITY_HIGH
    }
  }
}

private val bindVertexBuffers: PFN_vkCmdBindVertexBuffers = staticCFunction { _, first, count, buffers, offsets ->
  Calls.count++
  val addresses = List(count.toInt()) { checkNotNull(buffers)[it].toLong() }
  Calls.numbers = listOf(first.toLong()) + addresses + List(count.toInt()) { checkNotNull(offsets)[it].toLong() }
}

private val setBlendConstants: PFN_vkCmdSetBlendConstants = staticCFunction { _, constants ->
  Calls.numbers = List(4) { checkNotNull(constants)[it] }
}

private val createInstance: PFN_vkCreateInstance = staticCFunction { createInfo, _, instance ->
  val info = checkNotNull(createInfo).pointed
  Calls.texts = List(info.enabledExtensionCount.toInt()) {
    checkNotNull(checkNotNull(info.ppEnabledExtensionNames)[it]).toKString()
  }
  checkNotNull(instance).pointed.value = 80L.toCPointer()
  Calls.nextResult()
}

private val createDevice: PFN_vkCreateDevice = staticCFunction { _, _, _, device ->
  checkNotNull(device).pointed.value = 96L.toCPointer()
  VK_SUCCESS
}

private val enumerateVersion: PFN_vkEnumerateInstanceVersion = staticCFunction { version ->
  checkNotNull(version).pointed.value = VulkanApiVersion.V1_2.vulkanValue
  VK_SUCCESS
}

private val setPrivateData: PFN_vkSetPrivateData = staticCFunction { _, type, handle, slot, data ->
  Calls.numbers = listOf(type.toLong(), handle.toLong(), slot.toLong(), data.toLong())
  Calls.nextResult()
}

private val getPrivateData: PFN_vkGetPrivateData = staticCFunction { _, type, handle, slot, data ->
  Calls.numbers = listOf(type.toLong(), handle.toLong(), slot.toLong())
  checkNotNull(data).pointed.value = 5uL
}

class CallFunctionsTest {

  private val bufferInfo = VulkanBufferCreateInfo(
    size = 1024u,
    usage = VulkanBufferUsageFlags.VertexBuffer,
    sharingMode = VulkanSharingMode.Exclusive,
  )

  @BeforeTest
  fun resetCalls() {
    FakeVulkan.reset()
    Calls.reset()
  }

  @Test
  fun `a created object is returned`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateBuffer" to createBuffer)

    val buffer = vkCreateBuffer(deviceHandle(32), bufferInfo)

    assertEquals(bufferHandle(256), buffer)
    assertEquals(listOf<Number>(32L, VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO.toLong(), 1024L, 0L), Calls.numbers)
  }

  @Test
  fun `an error is thrown with the function and the result`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateBuffer" to createBuffer)
    Calls.results = listOf(VK_ERROR_OUT_OF_DEVICE_MEMORY)

    val failure = assertFailsWith<VulkanException> { vkCreateBuffer(deviceHandle(32), bufferInfo) }

    assertEquals("vkCreateBuffer", failure.functionName)
    assertEquals(VulkanResult.ErrorOutOfDeviceMemory, failure.result)
  }

  @Test
  fun `a function that is not available says what to enable`() {
    val device = deviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_2))

    val failure = assertFailsWith<IllegalStateException> {
      vkCmdPipelineBarrier2(commandBufferHandle(48, device), VulkanDependencyInfo())
    }

    assertContains(failure.message.orEmpty(), "enable Vulkan 1.3 or VK_KHR_synchronization2")
  }

  @Test
  fun `a success code other than success is returned`() {
    FakeVulkan.callableFunctions = mapOf("vkWaitForFences" to waitForFences)
    Calls.results = listOf(VK_TIMEOUT)

    val result = vkWaitForFences(
      deviceHandle(32),
      listOf(fenceHandle(64), fenceHandle(80)),
      waitAll = true,
      timeout = 9u,
    )

    assertEquals(VulkanResult.Timeout, result)
    assertEquals(listOf<Number>(64L, 80L, 1L, 9L), Calls.numbers)
  }

  @Test
  fun `an error of a function that returns its result is thrown`() {
    FakeVulkan.callableFunctions = mapOf("vkWaitForFences" to waitForFences)
    Calls.results = listOf(VK_ERROR_DEVICE_LOST)

    val failure = assertFailsWith<VulkanException> {
      vkWaitForFences(deviceHandle(32), listOf(fenceHandle(64)), waitAll = false, timeout = 0u)
    }

    assertEquals(VulkanResult.ErrorDeviceLost, failure.result)
  }

  @Test
  fun `an enumeration is repeated if the list grew`() {
    FakeVulkan.callableFunctions = mapOf("vkEnumeratePhysicalDevices" to enumerateDevices)
    Calls.results = listOf(VK_INCOMPLETE, VK_SUCCESS)
    val instance = instanceHandle(1)

    val devices = vkEnumeratePhysicalDevices(instance)

    assertEquals(listOf(physicalDeviceHandle(16), physicalDeviceHandle(32)), devices)
    assertTrue(devices.all { it.instance === instance })
    assertEquals(2, Calls.count)
  }

  @Test
  fun `an error of an enumeration is thrown`() {
    FakeVulkan.callableFunctions = mapOf("vkEnumeratePhysicalDevices" to enumerateDevices)
    Calls.results = listOf(VK_ERROR_INITIALIZATION_FAILED)

    val failure = assertFailsWith<VulkanException> { vkEnumeratePhysicalDevices(instanceHandle(1)) }

    assertEquals("vkEnumeratePhysicalDevices failed with ErrorInitializationFailed", failure.message)
  }

  @Test
  fun `an empty enumeration needs only one call`() {
    FakeVulkan.callableFunctions = mapOf("vkEnumeratePhysicalDevices" to enumerateNothing)

    assertEquals(emptyList(), vkEnumeratePhysicalDevices(instanceHandle(1)))
  }

  @Test
  fun `the groups contain devices of the instance`() {
    FakeVulkan.callableFunctions = mapOf("vkEnumeratePhysicalDeviceGroups" to enumerateGroups)
    val instance = instanceHandle(1)

    val group = vkEnumeratePhysicalDeviceGroups(instance).single()

    assertEquals(listOf(physicalDeviceHandle(48)), group.physicalDevices)
    assertTrue(group.physicalDevices.single().instance === instance)
    assertEquals(listOf<Number>(VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_GROUP_PROPERTIES.toLong()), Calls.numbers)
  }

  @Test
  fun `a list has the size that the input requests`() {
    FakeVulkan.callableFunctions = mapOf("vkAllocateCommandBuffers" to allocateCommandBuffers)
    val device = deviceHandle(32)
    val allocateInfo = VulkanCommandBufferAllocateInfo(
      commandPool = commandPoolHandle(64),
      level = VulkanCommandBufferLevel.Primary,
      commandBufferCount = 2u,
    )

    val commandBuffers = vkAllocateCommandBuffers(device, allocateInfo)

    assertEquals(listOf(commandBufferHandle(16, device), commandBufferHandle(32, device)), commandBuffers)
    assertTrue(commandBuffers.all { it.device === device })
  }

  @Test
  fun `lists in the chain of the result are filled by a second call`() {
    FakeVulkan.callableFunctions = mapOf("vkGetPhysicalDeviceProperties2" to getProperties2)

    val properties =
      vkGetPhysicalDeviceProperties2(physicalDeviceHandle(32), VulkanPhysicalDeviceHostImageCopyProperties)

    assertEquals(7u, properties.properties.vendorID)
    val copyProperties = properties[VulkanPhysicalDeviceHostImageCopyProperties]
    assertEquals(listOf(VulkanImageLayout.General), copyProperties.copySrcLayouts)
    assertEquals(emptyList(), copyProperties.copyDstLayouts)
    assertEquals(2, Calls.count)
  }

  @Test
  fun `each element of an enumeration has its own chain`() {
    FakeVulkan.callableFunctions = mapOf("vkGetPhysicalDeviceQueueFamilyProperties2" to getQueueFamilies)

    val families =
      vkGetPhysicalDeviceQueueFamilyProperties2(physicalDeviceHandle(32), VulkanQueueFamilyGlobalPriorityProperties)

    assertEquals(listOf(1u, 2u), families.map { it.queueFamilyProperties.queueCount })
    families.forEach { family ->
      val priorities = family[VulkanQueueFamilyGlobalPriorityProperties].priorities
      assertEquals(listOf(VulkanQueueGlobalPriority.High), priorities)
    }
  }

  @Test
  fun `lists with a common size are passed together`() {
    FakeVulkan.callableFunctions = mapOf("vkCmdBindVertexBuffers" to bindVertexBuffers)
    val commandBuffer = commandBufferHandle(48, deviceHandle(32))

    vkCmdBindVertexBuffers(commandBuffer, 3u, listOf(bufferHandle(64), null), offsets = listOf(8u, 0u))

    assertEquals(listOf<Number>(3L, 64L, 0L, 8L, 0L), Calls.numbers)
  }

  @Test
  fun `lists that need the same size but differ are rejected before the call`() {
    FakeVulkan.callableFunctions = mapOf("vkCmdBindVertexBuffers" to bindVertexBuffers)
    val commandBuffer = commandBufferHandle(48, deviceHandle(32))

    val failure = assertFailsWith<IllegalArgumentException> {
      vkCmdBindVertexBuffers(commandBuffer, 0u, listOf(bufferHandle(64), null), offsets = listOf(8u))
    }

    assertEquals("vkCmdBindVertexBuffers got 1 offsets, but 2 buffers", failure.message)
    assertEquals(0, Calls.count)
  }

  @Test
  fun `blend constants are passed as an array`() {
    FakeVulkan.callableFunctions = mapOf("vkCmdSetBlendConstants" to setBlendConstants)

    vkCmdSetBlendConstants(commandBufferHandle(48, deviceHandle(32)), VulkanBlendConstants(1f, 2f, 3f, 4f))

    assertEquals(listOf<Number>(1f, 2f, 3f, 4f), Calls.numbers)
  }

  @Test
  fun `a created instance knows its version and extensions`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateInstance" to createInstance)
    val createInfo = VulkanInstanceCreateInfo(
      applicationInfo = VulkanApplicationInfo(apiVersion = VulkanApiVersion.V1_3),
      enabledExtensionNames = listOf("VK_KHR_surface"),
    )

    val instance = vkCreateInstance(newLoader(), createInfo)

    assertEquals(instanceHandle(80), instance)
    assertEquals(VulkanApiVersion.V1_3, instance.apiVersion)
    assertEquals(setOf("VK_KHR_surface"), instance.enabledExtensions)
    assertEquals(listOf("VK_KHR_surface"), Calls.texts)
  }

  @Test
  fun `an instance without application info has the version Vulkan 1_0`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateInstance" to createInstance)

    assertEquals(VulkanApiVersion.V1_0, vkCreateInstance(newLoader(), VulkanInstanceCreateInfo()).apiVersion)
  }

  @Test
  fun `an instance that cannot be created is an error`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateInstance" to createInstance)
    Calls.results = listOf(VK_ERROR_INCOMPATIBLE_DRIVER)

    val failure = assertFailsWith<VulkanException> { vkCreateInstance(newLoader(), VulkanInstanceCreateInfo()) }

    assertEquals(VulkanResult.ErrorIncompatibleDriver, failure.result)
  }

  @Test
  fun `a created device knows its physical device and extensions`() {
    FakeVulkan.callableFunctions = mapOf("vkCreateDevice" to createDevice)
    val physicalDevice = physicalDeviceHandle(32)

    val device =
      vkCreateDevice(physicalDevice, VulkanDeviceCreateInfo(enabledExtensionNames = listOf("VK_KHR_swapchain")))

    assertEquals(deviceHandle(96), device)
    assertTrue(device.physicalDevice === physicalDevice)
    assertEquals(setOf("VK_KHR_swapchain"), device.enabledExtensions)
  }

  @Test
  fun `the version of the loader is returned`() {
    FakeVulkan.callableFunctions = mapOf("vkEnumerateInstanceVersion" to enumerateVersion)

    assertEquals(VulkanApiVersion.V1_2, vkEnumerateInstanceVersion(newLoader()))
  }

  @Test
  fun `a loader without the function for its version has Vulkan 1_0`() {
    FakeVulkan.missingFunctions = setOf("vkEnumerateInstanceVersion")

    assertEquals(VulkanApiVersion.V1_0, vkEnumerateInstanceVersion(newLoader()))
  }

  @Test
  fun `private data belongs to the type and the handle of an object`() {
    FakeVulkan.callableFunctions = mapOf("vkSetPrivateData" to setPrivateData, "vkGetPrivateData" to getPrivateData)
    val device = deviceHandle(32)
    val slot = privateDataSlotHandle(64)

    vkSetPrivateData(device, bufferHandle(128), slot, 5u)
    assertEquals(listOf<Number>(VK_OBJECT_TYPE_BUFFER.toLong(), 128L, 64L, 5L), Calls.numbers)

    assertEquals(5uL, vkGetPrivateData(device, device, slot))
    assertEquals(listOf<Number>(VK_OBJECT_TYPE_DEVICE.toLong(), 32L, 64L), Calls.numbers)
  }

  @Test
  fun `an error of private data is thrown`() {
    FakeVulkan.callableFunctions = mapOf("vkSetPrivateData" to setPrivateData)
    Calls.results = listOf(VK_ERROR_OUT_OF_HOST_MEMORY)

    val failure = assertFailsWith<VulkanException> {
      vkSetPrivateData(deviceHandle(32), bufferHandle(128), privateDataSlotHandle(64), 5u)
    }

    assertEquals("vkSetPrivateData failed with ErrorOutOfHostMemory", failure.message)
  }

  /** A loader keeps the functions that it found, so [FakeVulkan.loader] can have those of another test. */
  private fun newLoader() = VulkanLoader(FakeVulkan.loader.vkGetInstanceProcAddr)
}
