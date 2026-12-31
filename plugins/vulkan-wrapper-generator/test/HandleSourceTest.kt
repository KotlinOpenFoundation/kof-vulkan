package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class HandleSourceTest {

  @Test
  fun `a handle has the C type and its object type`() {
    val buffer = VulkanHandle("VkBuffer", VERSION_1_0, "VK_OBJECT_TYPE_BUFFER", isDispatchable = false)

    val source = handleSource(buffer, "Buffer")

    assertContains(source, "inline value class VulkanBufferHandle @VulkanNativeInterop constructor(")
    assertContains(source, "val nativePointer: VkBuffer,")
    assertContains(source, "get() = VulkanObjectType.Buffer")
  }

  @Test
  fun `a dispatchable handle is rejected`() {
    val device = VulkanHandle("VkDevice", VERSION_1_0, "VK_OBJECT_TYPE_DEVICE", isDispatchable = true)

    assertFailsWith<IllegalArgumentException> { handleSource(device, "Device") }
  }
}
