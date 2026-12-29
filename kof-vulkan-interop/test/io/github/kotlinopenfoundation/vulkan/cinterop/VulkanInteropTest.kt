package io.github.kotlinopenfoundation.vulkan.cinterop

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.value
import kotlin.test.Test
import kotlin.test.assertEquals

// The tests need no Vulkan loader or driver, as not every test machine has one.
@OptIn(ExperimentalForeignApi::class)
class VulkanInteropTest {

  @Test
  fun `macros computing versions are bound as constants`() {
    assertEquals((1u shl 22) or (4u shl 12), VK_API_VERSION_1_4)
  }

  @Test
  fun `structs have the size Vulkan expects on 64-bit platforms`() {
    assertEquals(64, sizeOf<VkInstanceCreateInfo>())
    assertEquals(504, sizeOf<VkPhysicalDeviceLimits>())
  }

  @Test
  fun `Vulkan functions are callable through their pointer types`() = memScoped {
    val enumerateInstanceVersion: PFN_vkEnumerateInstanceVersion = staticCFunction { version ->
      version?.pointed?.value = VK_API_VERSION_1_4
      VK_SUCCESS
    }
    val version = alloc<UIntVar>()

    val result = enumerateInstanceVersion(version.ptr)

    assertEquals(VK_SUCCESS, result)
    assertEquals(VK_API_VERSION_1_4, version.value)
  }
}
