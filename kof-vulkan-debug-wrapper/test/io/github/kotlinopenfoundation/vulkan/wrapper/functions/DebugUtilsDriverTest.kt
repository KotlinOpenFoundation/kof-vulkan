package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageSeverityFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageTypeFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.createDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.isMesaOnWindows
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.isValidated
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.queueFamily
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.submitCommands
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.withDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.withInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsLabelColorEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsLabelEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsObjectNameInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsObjectTagInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Features
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Uses the driver of the machine, and is skipped if there is none. */
class DebugUtilsDriverTest {

  @Test
  fun `a real loader sends a submitted message to the messengers that want it`() {
    withInstance(VulkanApiVersion.V1_1) { instance, messages ->
      val received = mutableListOf<VulkanDebugUtilsMessengerCallbackDataEXT>()
      val createInfo = VulkanDebugUtilsMessengerCreateInfoEXT(
        messageSeverity = VulkanDebugUtilsMessageSeverityFlagsEXT.Warning,
        messageType = VulkanDebugUtilsMessageTypeFlagsEXT.Validation,
        userCallback = { _, _, data -> received += data },
      )
      val messenger = vkCreateDebugUtilsMessengerEXT(instance, createInfo)
      val message = VulkanDebugUtilsMessengerCallbackDataEXT(
        messageIdName = "test",
        messageIdNumber = 5,
        message = "The buffer is too small",
        objects = listOf(VulkanDebugUtilsObjectNameInfoEXT(instance, "instance")),
      )

      val warning = VulkanDebugUtilsMessageSeverityFlagsEXT.Warning
      vkSubmitDebugUtilsMessageEXT(instance, warning, VulkanDebugUtilsMessageTypeFlagsEXT.Validation, message)
      vkSubmitDebugUtilsMessageEXT(instance, warning, VulkanDebugUtilsMessageTypeFlagsEXT.General, message)
      vkDestroyDebugUtilsMessengerEXT(instance, messenger)
      vkSubmitDebugUtilsMessageEXT(instance, warning, VulkanDebugUtilsMessageTypeFlagsEXT.Validation, message)

      assertEquals(listOf("The buffer is too small"), received.map { it.message })
      assertEquals(listOf<String?>("test"), received.map { it.messageIdName })
      assertEquals(2, messages.take().size)
    }
  }

  @Test
  fun `a real driver accepts names and tags and labels`() {
    val features = VulkanPhysicalDeviceVulkan13Features(synchronization2 = true)
    withDevice(VulkanApiVersion.V1_3, features) { device ->
      val buffer = createBuffer(device)
      vkSetDebugUtilsObjectNameEXT(device, VulkanDebugUtilsObjectNameInfoEXT(buffer, "vertices"))
      // it reports a missing name as a lack of memory
      if (!isMesaOnWindows(device.physicalDevice)) {
        vkSetDebugUtilsObjectNameEXT(device, VulkanDebugUtilsObjectNameInfoEXT(buffer, null))
      }
      vkSetDebugUtilsObjectTagEXT(device, VulkanDebugUtilsObjectTagInfoEXT(buffer, 1u, byteArrayOf(1, 2, 3)))

      val label = VulkanDebugUtilsLabelEXT("draw", VulkanDebugUtilsLabelColorEXT(1f, 0f, 0f, 1f))
      val queue = vkGetDeviceQueue(device, queueFamily, queueIndex = 0u)
      val commandPool = vkCreateCommandPool(device, VulkanCommandPoolCreateInfo(queueFamilyIndex = queueFamily))
      vkQueueInsertDebugUtilsLabelEXT(queue, label)
      vkQueueBeginDebugUtilsLabelEXT(queue, label)
      submitCommands(device, commandPool) { commandBuffer ->
        vkCmdBeginDebugUtilsLabelEXT(commandBuffer, label)
        vkCmdInsertDebugUtilsLabelEXT(commandBuffer, label)
        vkCmdEndDebugUtilsLabelEXT(commandBuffer)
      }
      vkQueueEndDebugUtilsLabelEXT(queue)

      vkDestroyCommandPool(device, commandPool)
      vkDestroyBuffer(device, buffer)
    }
  }

  @Test
  fun `the validation layers report the name of a buffer that is used wrongly`() {
    withInstance(VulkanApiVersion.V1_1) { instance, messages ->
      if (!isValidated(instance)) return@withInstance println("Skipped the test without the validation layers")

      val device = createDevice(vkEnumeratePhysicalDevices(instance).first())
      val buffer = createBuffer(device)
      vkSetDebugUtilsObjectNameEXT(device, VulkanDebugUtilsObjectNameInfoEXT(buffer, "vertices"))

      vkDestroyDevice(device)

      val message = messages.take().single()
      assertContains(message, "VUID-vkDestroyDevice-device-")
      assertContains(message, "vertices")
    }
  }

  private fun createBuffer(device: VulkanDeviceHandle): VulkanBufferHandle = vkCreateBuffer(
    device,
    VulkanBufferCreateInfo(
      size = 1024u,
      usage = VulkanBufferUsageFlags.VertexBuffer,
      sharingMode = VulkanSharingMode.Exclusive,
    ),
  )
}
