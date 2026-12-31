@file:OptIn(
  ExperimentalForeignApi::class,
  ObsoleteWorkersApi::class,
  VulkanModuleApi::class,
  VulkanNativeInterop::class,
)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_INITIALIZATION_FAILED
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkApplicationInfo
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBaseOutStructure
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.ScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfoExtension
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.value
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val INSTANCE = 80L

private val events = mutableListOf<String>()
private var creationResult = VK_SUCCESS

private val createInstance: PFN_vkCreateInstance = staticCFunction { _, _, instance ->
  events += "create"
  checkNotNull(instance).pointed.value = INSTANCE.toCPointer()
  creationResult
}

private val destroyInstance: PFN_vkDestroyInstance = staticCFunction { _, _ -> events += "destroy" }

/** An element of the chain that Vulkan uses until the instance is destroyed. */
private class UsedExtension(private val name: String) : VulkanInstanceCreateInfoExtension {

  override fun writeChainElement(scratch: ScratchBuffer): CPointer<VkBaseOutStructure> {
    scratch.closeAfterCall(AutoCloseable { events += "close $name" })
    return scratch.alloc<VkApplicationInfo>().ptr.reinterpret()
  }
}

class VulkanInstanceResourcesTest {

  private val buffer = bufferHandle(16)
  private val fence = fenceHandle(16)

  @BeforeTest
  fun resetDriver() {
    events.clear()
    creationResult = VK_SUCCESS
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf("vkCreateInstance" to createInstance, "vkDestroyInstance" to destroyInstance)
  }

  @Test
  fun `what an instance uses is closed after it was destroyed`() {
    val createInfo = VulkanInstanceCreateInfo(next = listOf(UsedExtension("first"), UsedExtension("second")))

    val _ = vkCreateInstance(newLoader(), createInfo)
    // another handle of the same instance
    vkDestroyInstance(instanceHandle(INSTANCE))

    assertEquals(listOf("create", "destroy", "close first", "close second"), events)
  }

  @Test
  fun `what an instance would use is closed if it cannot be created`() {
    creationResult = VK_ERROR_INITIALIZATION_FAILED
    val createInfo = VulkanInstanceCreateInfo(next = listOf(UsedExtension("extension")))

    assertFailsWith<VulkanException> { vkCreateInstance(newLoader(), createInfo) }

    assertEquals(listOf("create", "close extension"), events)
  }

  @Test
  fun `the resources of an object do not belong to another one with the same address`() {
    val instance = instanceHandle(INSTANCE)
    VulkanInstanceResources.add(instance, buffer, listOf(resource("buffer")))
    VulkanInstanceResources.add(instance, fence, listOf(resource("fence")))
    VulkanInstanceResources.add(instanceHandle(96), buffer, listOf(resource("other instance")))

    assertEquals(listOf("close buffer"), closed(instance, buffer))
    assertEquals(emptyList(), closed(instance, buffer))
    assertEquals(listOf("close fence"), closed(instance, instance))
    assertEquals(listOf("close other instance"), closed(instanceHandle(96), buffer))
  }

  @Test
  fun `an object can get resources several times`() {
    val instance = instanceHandle(INSTANCE)
    VulkanInstanceResources.add(instance, instance, listOf(resource("first")))
    VulkanInstanceResources.add(instance, instance, listOf(resource("second")))

    assertEquals(listOf("close first", "close second"), closed(instance, instance))
  }

  @Test
  fun `several threads can add and remove resources`() {
    val workers = List(4) { Worker.start() }

    val removedCounts = workers.mapIndexed { index, worker ->
      worker.execute(TransferMode.SAFE, { 1_000L * (index + 1) }) { address ->
        (1..500).sumOf {
          val instance = instanceHandle(address)
          VulkanInstanceResources.add(instance, instance, listOf(AutoCloseable { }))
          VulkanInstanceResources.remove(instance, instance).size
        }
      }
    }.map { it.result }
    workers.forEach { it.requestTermination().result }

    assertEquals(listOf(500, 500, 500, 500), removedCounts)
  }

  private fun resource(name: String) = AutoCloseable { events += "close $name" }

  private fun closed(instance: VulkanInstanceHandle, owner: VulkanObject): List<String> {
    events.clear()
    VulkanInstanceResources.remove(instance, owner).forEach { it.close() }
    return events.toList()
  }

  /** A loader that has not loaded its functions yet. */
  private fun newLoader() = VulkanLoader(FakeVulkan.loader.vkGetInstanceProcAddr)
}
