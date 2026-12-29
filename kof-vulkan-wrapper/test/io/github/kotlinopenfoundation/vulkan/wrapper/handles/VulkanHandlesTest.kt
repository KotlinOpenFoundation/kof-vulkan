package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanObjectType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Without any opt-in, as applications must be able to use handles without the C interop API. */
class VulkanHandlesTest {

  @Test
  fun `handles know their object type and address`() {
    val objects = listOf(instanceHandle(16), deviceHandle(32), bufferHandle(48))

    assertEquals(
      listOf(VulkanObjectType.Instance, VulkanObjectType.Device, VulkanObjectType.Buffer),
      objects.map { it.objectType },
    )
    assertEquals(listOf<ULong>(16u, 32u, 48u), objects.map { it.address() })
  }

  @Test
  fun `the upper bits of an address are kept`() {
    assertEquals(ULong.MAX_VALUE, bufferHandle(-1).address())
  }

  @Test
  fun `handles with the same pointer are equal`() {
    assertEquals(bufferHandle(16), bufferHandle(16))
    assertEquals(deviceHandle(16), deviceHandle(16))
    assertEquals(deviceHandle(16).hashCode(), deviceHandle(16).hashCode())
  }

  @Test
  fun `handles with different pointers or types are not equal`() {
    assertNotEquals(deviceHandle(16), deviceHandle(32))
    assertNotEquals<VulkanObject>(instanceHandle(16), deviceHandle(16))
  }

  @Test
  fun `a queue knows its device`() {
    val device = deviceHandle(16)

    assertEquals(device, queueHandle(32, device).device)
  }
}
