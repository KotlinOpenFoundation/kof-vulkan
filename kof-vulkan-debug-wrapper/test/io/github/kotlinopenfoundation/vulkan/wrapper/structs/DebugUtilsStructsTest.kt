@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_OBJECT_TYPE_BUFFER
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CALLBACK_DATA_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_NAME_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_TAG_INFO_EXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsObjectNameInfoEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsObjectTagInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.DebugUtilsMessengerEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.bufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class DebugUtilsStructsTest {

  private val buffer = bufferHandle(80)

  @Test
  fun `the name of an object is written with its type and handle`() = withScratchBuffer { scratch ->
    val native = scratch.alloc<VkDebugUtilsObjectNameInfoEXT>()

    VulkanDebugUtilsObjectNameInfoEXT(buffer, "vertices").writeTo(native, scratch)

    assertEquals(VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_NAME_INFO_EXT, native.sType)
    assertEquals(VK_OBJECT_TYPE_BUFFER, native.objectType)
    assertEquals(80u, native.objectHandle)
    assertEquals("vertices", native.pObjectName?.toKString())
  }

  @Test
  fun `the name of an object can be removed`() = withScratchBuffer { scratch ->
    val native = scratch.alloc<VkDebugUtilsObjectNameInfoEXT>()

    VulkanDebugUtilsObjectNameInfoEXT(buffer, null).writeTo(native, scratch)

    assertNull(native.pObjectName)
  }

  @Test
  fun `the tag of an object is written`() = withScratchBuffer { scratch ->
    val native = scratch.alloc<VkDebugUtilsObjectTagInfoEXT>()

    VulkanDebugUtilsObjectTagInfoEXT(buffer, tagName = 7u, tag = byteArrayOf(1, 2, 3)).writeTo(native, scratch)

    assertEquals(VK_STRUCTURE_TYPE_DEBUG_UTILS_OBJECT_TAG_INFO_EXT, native.sType)
    assertEquals(VK_OBJECT_TYPE_BUFFER, native.objectType)
    assertEquals(80u, native.objectHandle)
    assertEquals(7u, native.tagName)
    assertEquals(3u, native.tagSize)
    assertContentEquals(byteArrayOf(1, 2, 3), native.pTag?.reinterpret<ByteVar>()?.readBytes(3))
  }

  @Test
  fun `tags with the same data are equal`() {
    val tag = VulkanDebugUtilsObjectTagInfoEXT(buffer, tagName = 7u, tag = byteArrayOf(1, 2, 3))

    assertEquals(tag, tag.copy(tag = byteArrayOf(1, 2, 3)))
    assertEquals(tag.hashCode(), tag.copy(tag = byteArrayOf(1, 2, 3)).hashCode())
    assertNotEquals(tag, tag.copy(tag = byteArrayOf(1, 2)))
    assertNotEquals(tag, tag.copy(tagName = 8u))
  }

  @Test
  fun `a message is read as it was written`() {
    val label = VulkanDebugUtilsLabelEXT("frame", VulkanDebugUtilsLabelColorEXT(0.25f, 0.5f, 0.75f, 1f))
    val message = VulkanDebugUtilsMessengerCallbackDataEXT(
      messageIdName = "VUID-1",
      messageIdNumber = -5,
      message = "The buffer is too small",
      queueLabels = listOf(label, VulkanDebugUtilsLabelEXT("queue")),
      cmdBufLabels = listOf(label.copy(labelName = "draw")),
      objects = listOf(
        VulkanDebugUtilsObjectNameInfoEXT(buffer, "vertices"),
        VulkanDebugUtilsObjectNameInfoEXT(VulkanObjectType.DebugUtilsMessengerEXT, 96u),
      ),
    )

    assertEquals(message, writtenAndRead(message))
  }

  @Test
  fun `a message without optional parts is read`() {
    val message = VulkanDebugUtilsMessengerCallbackDataEXT(messageIdNumber = 0)

    assertEquals(message, writtenAndRead(message))
  }

  private fun writtenAndRead(message: VulkanDebugUtilsMessengerCallbackDataEXT) = withScratchBuffer { scratch ->
    val native = scratch.alloc<VkDebugUtilsMessengerCallbackDataEXT>()
    message.writeTo(native, scratch)
    assertEquals(VK_STRUCTURE_TYPE_DEBUG_UTILS_MESSENGER_CALLBACK_DATA_EXT, native.sType)
    readCallbackData(native)
  }
}
