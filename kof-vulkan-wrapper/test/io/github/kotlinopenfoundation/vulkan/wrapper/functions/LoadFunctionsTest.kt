@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_HOST_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.INCOMPLETE
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.physicalDeviceHandle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoadFunctionsTest {

  @BeforeTest
  fun resetVulkan() = FakeVulkan.reset()

  @Test
  fun `a function of the requested version has its core name`() {
    val instance = instanceHandle(16, VulkanApiVersion.V1_3)
    val device = deviceHandle(32, instance, enabledExtensions = listOf("VK_KHR_synchronization2"))

    assertEquals("vkCmdPipelineBarrier2", FakeVulkan.nameOf(device.functions.vkCmdPipelineBarrier2))
    assertTrue(device.supportsFunction("vkCmdPipelineBarrier2"))
  }

  @Test
  fun `a function of a later version comes from an enabled extension`() {
    val instance = instanceHandle(16, VulkanApiVersion.V1_2)
    val device = deviceHandle(32, instance, enabledExtensions = listOf("VK_KHR_synchronization2"))

    assertEquals("vkCmdPipelineBarrier2KHR", FakeVulkan.nameOf(device.functions.vkCmdPipelineBarrier2))
    assertTrue(device.supportsFunction("vkCmdPipelineBarrier2"))
  }

  @Test
  fun `a function that the driver has must not be used without its version or extension`() {
    val device = deviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_2))

    assertNull(device.functions.vkCmdPipelineBarrier2)
    assertFalse(device.supportsFunction("vkCmdPipelineBarrier2"))
    assertFalse("vkCmdPipelineBarrier2" in FakeVulkan.deviceNames)

    val failure = assertFailsWith<IllegalStateException> {
      device.functions.source.notAvailable("vkCmdPipelineBarrier2")
    }
    assertEquals(
      "vkCmdPipelineBarrier2 is not available for this VkDevice: enable Vulkan 1.3 or VK_KHR_synchronization2",
      failure.message,
    )
  }

  @Test
  fun `the version of the physical device limits the functions`() {
    FakeVulkan.deviceVersion = VulkanApiVersion.of(major = 1u, minor = 1u, patch = 200u)
    val device = deviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_3))

    assertEquals(FakeVulkan.deviceVersion, device.physicalDevice.apiVersion)
    assertTrue(device.supportsFunction("vkTrimCommandPool"))
    assertFalse(device.supportsFunction("vkCreateRenderPass2"))
  }

  @Test
  fun `the requested version limits the functions`() {
    val device = deviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_1))

    assertEquals(VulkanApiVersion.V1_1, device.physicalDevice.apiVersion)
    assertTrue(device.supportsFunction("vkTrimCommandPool"))
    assertFalse(device.supportsFunction("vkCreateRenderPass2"))
  }

  @Test
  fun `the version zero means Vulkan 1_0`() {
    val instance = instanceHandle(16, VulkanApiVersion(0u))

    assertEquals(VulkanApiVersion.V1_0, instance.apiVersion)
    assertTrue(instance.supportsFunction("vkEnumeratePhysicalDevices"))
    assertFalse(instance.supportsFunction("vkEnumeratePhysicalDeviceGroups"))
  }

  @Test
  fun `a function can need two extensions`() {
    val instance = instanceHandle(16, VulkanApiVersion.V1_0)
    val push = deviceHandle(32, instance, listOf("VK_KHR_push_descriptor"))
    val pushAndTemplate =
      deviceHandle(48, instance, listOf("VK_KHR_push_descriptor", "VK_KHR_descriptor_update_template"))

    assertFalse(push.supportsFunction("vkCmdPushDescriptorSetWithTemplate"))
    assertTrue(pushAndTemplate.supportsFunction("vkCmdPushDescriptorSetWithTemplate"))
  }

  @Test
  fun `a function can need an extension and a version`() {
    val device = deviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_1), listOf("VK_KHR_push_descriptor"))

    assertEquals(
      "vkCmdPushDescriptorSetWithTemplateKHR",
      FakeVulkan.nameOf(device.functions.vkCmdPushDescriptorSetWithTemplate),
    )
  }

  @Test
  fun `another available variant replaces one that the driver does not have`() {
    FakeVulkan.missingFunctions = setOf("vkCmdPipelineBarrier2")
    val device = deviceHandle(32, enabledExtensions = listOf("VK_KHR_synchronization2"))

    assertEquals("vkCmdPipelineBarrier2KHR", FakeVulkan.nameOf(device.functions.vkCmdPipelineBarrier2))
  }

  @Test
  fun `a function that the driver should have but does not is reported as such`() {
    FakeVulkan.missingFunctions = setOf("vkCmdDraw")
    val device = deviceHandle(32)

    assertNull(device.functions.vkCmdDraw)
    val failure = assertFailsWith<IllegalStateException> { device.functions.source.notAvailable("vkCmdDraw") }
    assertContains(failure.message.orEmpty(), "the Vulkan driver does not have it")
  }

  @Test
  fun `functions of a physical device come from extensions of the instance`() {
    val instance = instanceHandle(16, VulkanApiVersion.V1_0, listOf("VK_KHR_get_physical_device_properties2"))
    val physicalDevice = physicalDeviceHandle(32, instance)

    assertEquals(
      "vkGetPhysicalDeviceProperties2KHR",
      FakeVulkan.nameOf(physicalDevice.functions.vkGetPhysicalDeviceProperties2),
    )
  }

  @Test
  fun `functions of a physical device come from extensions that it supports`() {
    FakeVulkan.deviceExtensions = listOf("VK_KHR_swapchain", "VK_EXT_tooling_info")
    val physicalDevice = physicalDeviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_2))

    assertEquals(
      "vkGetPhysicalDeviceToolPropertiesEXT",
      FakeVulkan.nameOf(physicalDevice.functions.vkGetPhysicalDeviceToolProperties),
    )
  }

  @Test
  fun `the extensions of a physical device are only queried if a function needs them`() {
    val physicalDevice = physicalDeviceHandle(32)

    assertNotNull(physicalDevice.functions.vkGetPhysicalDeviceToolProperties)
    assertEquals(0, FakeVulkan.enumerationCount)
  }

  @Test
  fun `the extensions of a physical device are queried again if their number grew`() {
    FakeVulkan.deviceExtensions = listOf("VK_EXT_tooling_info")
    FakeVulkan.enumerationResults = listOf(INCOMPLETE, VK_SUCCESS)
    val physicalDevice = physicalDeviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_2))

    assertTrue(physicalDevice.supportsFunction("vkGetPhysicalDeviceToolProperties"))
    assertEquals(2, FakeVulkan.enumerationCount)
  }

  @Test
  fun `an error of the query for extensions is thrown`() {
    FakeVulkan.deviceExtensions = listOf("VK_EXT_tooling_info")
    FakeVulkan.enumerationResults = listOf(VK_ERROR_OUT_OF_HOST_MEMORY)
    val physicalDevice = physicalDeviceHandle(32, instanceHandle(16, VulkanApiVersion.V1_2))

    val failure = assertFailsWith<VulkanException> {
      physicalDevice.supportsFunction("vkGetPhysicalDeviceToolProperties")
    }
    assertEquals(VulkanResult.ErrorOutOfHostMemory, failure.result)
    assertEquals("vkEnumerateDeviceExtensionProperties failed with ErrorOutOfHostMemory", failure.message)
  }

  @Test
  fun `functions are loaded for the most specific handle and only once`() {
    val device = deviceHandle(32)
    assertNotNull(device.functions.vkCmdDraw)
    assertNotNull(device.functions.vkCmdDraw)

    assertEquals(1, FakeVulkan.deviceNames.count { it == "vkCmdDraw" })
    assertFalse("vkCmdDraw" in FakeVulkan.instanceNames)
    assertEquals(emptyList(), FakeVulkan.globalNames)
  }

  @Test
  fun `the loader has the functions without a handle`() {
    FakeVulkan.missingFunctions = setOf("vkEnumerateInstanceVersion")
    val loader = FakeVulkan.loader

    assertTrue(loader.supportsFunction("vkCreateInstance"))
    assertFalse(loader.supportsFunction("vkEnumerateInstanceVersion"))
    assertEquals(listOf("vkCreateInstance", "vkEnumerateInstanceVersion"), FakeVulkan.globalNames)
  }

  @Test
  fun `the name of an unknown function or one of another handle is rejected`() {
    val device = deviceHandle(32)

    assertFailsWith<IllegalArgumentException> { device.supportsFunction("vkCmdPipelineBarier2") }
    assertFailsWith<IllegalArgumentException> { device.supportsFunction("vkEnumeratePhysicalDevices") }
  }
}
