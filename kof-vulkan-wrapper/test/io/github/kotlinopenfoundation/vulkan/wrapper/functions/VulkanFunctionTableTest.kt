@file:OptIn(ExperimentalForeignApi::class, ObsoleteWorkersApi::class, VulkanModuleApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.deviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.physicalDeviceHandle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

private const val DEBUG = "VK_EXT_debug_utils"
private const val SURFACE = "VK_KHR_surface"

private class DebugFunctions(source: VulkanFunctionSource) {
  val setName = source.find("vkSetDebugUtilsObjectNameEXT")

  companion object : VulkanFunctionTable<DebugFunctions> {
    override val variantsByFunction =
      mapOf("vkSetDebugUtilsObjectNameEXT" to listOf(VulkanFunctionVariant("vkSetDebugUtilsObjectNameEXT", DEBUG)))

    override fun load(source: VulkanFunctionSource) = DebugFunctions(source)
  }
}

private class SurfaceFunctions(source: VulkanFunctionSource) {
  val destroy = source.find("vkDestroySurfaceKHR")

  companion object : VulkanFunctionTable<SurfaceFunctions> {
    override val variantsByFunction =
      mapOf("vkDestroySurfaceKHR" to listOf(VulkanFunctionVariant("vkDestroySurfaceKHR", SURFACE)))

    override fun load(source: VulkanFunctionSource) = SurfaceFunctions(source)
  }
}

class VulkanFunctionTableTest {

  private val instance = instanceHandle(16, VulkanApiVersion.V1_0, enabledExtensions = listOf(DEBUG, SURFACE))

  @BeforeTest
  fun resetVulkan() = FakeVulkan.reset()

  @Test
  fun `each handle loads the functions of a module once`() {
    val debugFunctions = instance.functionsOf(DebugFunctions)

    assertEquals("vkSetDebugUtilsObjectNameEXT", FakeVulkan.nameOf(debugFunctions.setName))
    assertEquals("vkDestroySurfaceKHR", FakeVulkan.nameOf(instance.functionsOf(SurfaceFunctions).destroy))
    assertSame(debugFunctions, instance.functionsOf(DebugFunctions))
    assertEquals(listOf("vkSetDebugUtilsObjectNameEXT", "vkDestroySurfaceKHR"), FakeVulkan.instanceNames)
  }

  @Test
  fun `functions of a module need its extension`() {
    val withoutExtension = instanceHandle(32)

    assertNull(withoutExtension.functionsOf(DebugFunctions).setName)
    assertNull(physicalDeviceHandle(48, withoutExtension).functionsOf(DebugFunctions).setName)
    assertNull(deviceHandle(64, withoutExtension).functionsOf(DebugFunctions).setName)
  }

  @Test
  fun `a physical device has the functions of an instance extension`() {
    val functions = physicalDeviceHandle(32, instance).functionsOf(SurfaceFunctions)

    assertEquals("vkDestroySurfaceKHR", FakeVulkan.nameOf(functions.destroy))
  }

  @Test
  fun `a device function of an instance extension is loaded for the device`() {
    val functions = deviceHandle(32, instance).functionsOf(DebugFunctions)

    assertEquals("vkSetDebugUtilsObjectNameEXT", FakeVulkan.nameOf(functions.setName))
    assertEquals(listOf("vkSetDebugUtilsObjectNameEXT"), FakeVulkan.deviceNames)
  }

  @Test
  fun `a device function of an instance extension comes from the instance with an old loader`() {
    FakeVulkan.functionsMissingForDevices = setOf("vkSetDebugUtilsObjectNameEXT")

    val functions = deviceHandle(32, instance).functionsOf(DebugFunctions)

    assertEquals("vkSetDebugUtilsObjectNameEXT", FakeVulkan.nameOf(functions.setName))
  }

  @Test
  fun `a function of a device extension never comes from the instance`() {
    FakeVulkan.functionsMissingForDevices = setOf("vkSetDebugUtilsObjectNameEXT")
    val device = deviceHandle(32, instanceHandle(16), enabledExtensions = listOf(DEBUG))

    assertNull(device.functionsOf(DebugFunctions).setName)
  }

  @Test
  fun `threads that load the functions at the same time get the same object`() {
    val workers = List(4) { Worker.start() }

    repeat(50) {
      val device = deviceHandle(32, instanceHandle(16))
      val futures = workers.map { worker ->
        worker.execute(TransferMode.SAFE, { device }) { it.functionsOf(EmptyFunctions) }
      }
      assertEquals(1, futures.map { it.result }.toSet().size)
    }

    workers.forEach { it.requestTermination().result }
  }
}

/** Without functions, as the fake driver can only be called by one thread. */
private class EmptyFunctions private constructor() {
  companion object : VulkanFunctionTable<EmptyFunctions> {
    override val variantsByFunction = emptyMap<String, List<VulkanFunctionVariant>>()

    override fun load(source: VulkanFunctionSource) = EmptyFunctions()
  }
}
