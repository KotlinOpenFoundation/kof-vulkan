@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDeviceCreateInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceDriverProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceIDProperties
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceProperties2
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPhysicalDeviceVulkan13Features
import io.github.kotlinopenfoundation.vulkan.cinterop.VkStructureType
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.uuid.Uuid

private const val UNKNOWN_TYPE: VkStructureType = 4711u

class ChainsTest {

  @Test
  fun `structs are linked in their order`() {
    val createInfo = deviceCreateInfo(
      VulkanPhysicalDeviceVulkan12Features(timelineSemaphore = true),
      VulkanPhysicalDeviceVulkan13Features(synchronization2 = true),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDeviceCreateInfo>()
      createInfo.writeTo(native, buffer)

      assertEquals(VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO, native.sType)
      assertEquals(
        listOf(
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES,
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES,
        ),
        structureTypes(native.pNext),
      )
      val last = structs(native.pNext).last().reinterpret<VkPhysicalDeviceVulkan13Features>().pointed
      assertEquals(1u, last.synchronization2)
      assertEquals(0u, last.dynamicRendering)
    }
  }

  @Test
  fun `an empty chain is a null pointer`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDeviceCreateInfo>()
      deviceCreateInfo().writeTo(native, buffer)

      assertNull(native.pNext)
    }
  }

  @Test
  fun `the chain of a struct in a chain follows it`() {
    val features = VulkanPhysicalDeviceFeatures2(
      features = VulkanPhysicalDeviceFeatures(),
      next = listOf(VulkanPhysicalDeviceVulkan12Features()),
    )

    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkDeviceCreateInfo>()
      deviceCreateInfo(features, VulkanPhysicalDeviceVulkan13Features()).writeTo(native, buffer)

      assertEquals(
        listOf(
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2,
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES,
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES,
        ),
        structureTypes(native.pNext),
      )
    }
  }

  @Test
  fun `a raw struct is linked and its previous chain is ignored`() {
    withScratchBuffer { buffer ->
      val raw = rawStruct(buffer)
      raw.nativePointer.reinterpret<VkBaseOutStructure>().pointed.pNext = raw.nativePointer.reinterpret()
      val native = buffer.alloc<VkDeviceCreateInfo>()

      withScratchBuffer {
        deviceCreateInfo(raw, VulkanPhysicalDeviceVulkan13Features()).writeTo(native, it)
        assertEquals(raw.nativePointer, native.pNext)
        assertEquals(
          listOf(UNKNOWN_TYPE, VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES),
          structureTypes(native.pNext),
        )
      }

      withScratchBuffer { deviceCreateInfo(raw).writeTo(native, it) }
      assertEquals(listOf(UNKNOWN_TYPE), structureTypes(native.pNext))
    }
  }

  @Test
  fun `a raw struct cannot be used twice in a chain`() {
    withScratchBuffer { buffer ->
      val raw = rawStruct(buffer)
      val native = buffer.alloc<VkDeviceCreateInfo>()
      val nested = VulkanPhysicalDeviceFeatures2(VulkanPhysicalDeviceFeatures(), next = listOf(raw))

      listOf(
        deviceCreateInfo(raw, raw),
        deviceCreateInfo(raw, VulkanPhysicalDeviceVulkan13Features(), raw),
        deviceCreateInfo(raw, nested),
        deviceCreateInfo(nested, raw),
      ).forEach { createInfo ->
        assertFailsWith<IllegalArgumentException> { withScratchBuffer { createInfo.writeTo(native, it) } }
      }
    }
  }

  @Test
  fun `a raw struct cannot be used in two chains of a call`() {
    withScratchBuffer { buffer ->
      val raw = rawStruct(buffer)
      val first = buffer.alloc<VkDeviceCreateInfo>()
      val second = buffer.alloc<VkDeviceCreateInfo>()
      deviceCreateInfo(raw, VulkanPhysicalDeviceVulkan13Features()).writeTo(first, buffer)

      assertFailsWith<IllegalArgumentException> { deviceCreateInfo(raw).writeTo(second, buffer) }
      assertEquals(
        listOf(UNKNOWN_TYPE, VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES),
        structureTypes(first.pNext),
      )
    }
  }

  @Test
  fun `queried structs are read by the name of their class`() {
    withScratchBuffer { buffer ->
      val raw = rawStruct(buffer)
      val keys = listOf(VulkanPhysicalDeviceDriverProperties, raw, VulkanPhysicalDeviceIDProperties)
      val native = buffer.alloc<VkPhysicalDeviceProperties2>()
      native.prepareForReading(buffer, keys)

      assertEquals(VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2, native.sType)
      assertEquals(
        listOf(
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES,
          UNKNOWN_TYPE,
          VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ID_PROPERTIES,
        ),
        structureTypes(native.pNext),
      )
      fillAsDriver(native)
      val properties = native.read(keys)

      assertEquals("A", properties[VulkanPhysicalDeviceDriverProperties].driverName)
      assertSame(raw, properties[raw])
      val identifiers = properties[VulkanPhysicalDeviceIDProperties]
      assertEquals(Uuid.parse("00010203-0405-0607-0809-0a0b0c0d0e0f"), identifiers.deviceUUID.value)
      assertEquals(0x0706050403020100uL, identifiers.deviceLUID.value)
    }
  }

  @Test
  fun `getting a struct that was not queried fails`() {
    withScratchBuffer { buffer ->
      val native = buffer.alloc<VkPhysicalDeviceProperties2>()
      native.prepareForReading(buffer)
      val properties = native.read()

      val exception = assertFailsWith<IllegalArgumentException> { properties[VulkanPhysicalDeviceDriverProperties] }
      assertEquals("The struct for the key VulkanPhysicalDeviceDriverProperties was not queried", exception.message)
      assertFailsWith<IllegalArgumentException> { properties[rawStruct(buffer)] }
    }
  }

  private fun fillAsDriver(native: VkPhysicalDeviceProperties2) {
    val (driver, _, identifiers) = structs(native.pNext)
    driver.reinterpret<VkPhysicalDeviceDriverProperties>().pointed.driverName[0] = 'A'.code.toByte()
    val nativeIdentifiers = identifiers.reinterpret<VkPhysicalDeviceIDProperties>().pointed
    repeat(16) { nativeIdentifiers.deviceUUID[it] = it.toUByte() }
    repeat(8) { nativeIdentifiers.deviceLUID[it] = it.toUByte() }
  }

  private fun deviceCreateInfo(vararg next: VulkanDeviceCreateInfoExtension) =
    VulkanDeviceCreateInfo(queueCreateInfos = emptyList(), next = next.toList())

  private fun rawStruct(buffer: ScratchBuffer): VulkanRawStruct {
    val struct = buffer.alloc<VkBaseOutStructure>()
    struct.sType = UNKNOWN_TYPE
    return VulkanRawStruct(struct.ptr)
  }

  private fun structs(first: COpaquePointer?) =
    generateSequence(first?.reinterpret<VkBaseOutStructure>()) { it.pointed.pNext }.toList()

  private fun structureTypes(first: COpaquePointer?): List<VkStructureType> = structs(first).map { it.pointed.sType }
}
