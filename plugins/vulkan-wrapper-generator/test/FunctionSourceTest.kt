package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class FunctionSourceTest {

  private val resultNames = mapOf(
    "VK_SUCCESS" to "Success",
    "VK_TIMEOUT" to "Timeout",
    "VK_ERROR_UNKNOWN" to "ErrorUnknown",
    "VK_ERROR_DEVICE_LOST" to "ErrorDeviceLost",
    "VK_ERROR_OUT_OF_HOST_MEMORY" to "ErrorOutOfHostMemory",
  )

  private val function = VulkanFunction("vkUse", CoreVersion("1.2"), "void", emptyList(), emptyList())

  @Test
  fun `a function has its parameters and its result`() {
    val parameters = listOf(FunctionParameter("device", "VulkanDeviceHandle"), FunctionParameter("size", "UInt", "0u"))

    val source = sourceOf(WrapperFunction(function, parameters, "ULong", listOf("return 1u")))

    assertContains(
      source,
      " */\nfun vkUse(\n  device: VulkanDeviceHandle,\n  size: UInt = 0u,\n): ULong {\n  return 1u\n}\n",
    )
  }

  @Test
  fun `unused results are reported by the compiler`() {
    assertContains(sourceOf(wrapperFunction(function)), "\n@file:MustUseReturnValues\n")
  }

  @Test
  fun `the comment has the reference page and the version`() {
    val source = sourceOf(wrapperFunction(function))

    assertContains(source, "/**\n * The Vulkan function [vkUse](https://")
    assertContains(source, " *\n * @since Vulkan 1.2\n */")
    assertFalse("@throws" in source)
    assertFalse("Other threads" in source)
  }

  @Test
  fun `the comment has all that a function of an extension needs`() {
    val variants = listOf(
      VulkanFunctionVariant("vkUse", setOf("VK_KHR_swapchain", "VK_VERSION_1_1")),
      VulkanFunctionVariant("vkUse", setOf("VK_KHR_device_group", "VK_KHR_surface")),
    )
    val extensionFunction = function.copy(origin = VulkanExtension("VK_KHR_swapchain"), variants = variants)

    assertContains(
      sourceOf(wrapperFunction(extensionFunction)),
      " * @since `VK_KHR_swapchain` with Vulkan 1.1, or `VK_KHR_device_group` with `VK_KHR_surface`\n */",
    )
  }

  @Test
  fun `the comment has the errors of the core that are not general`() {
    val errors = listOf(
      "VK_ERROR_OUT_OF_HOST_MEMORY", "VK_ERROR_DEVICE_LOST", "VK_ERROR_UNKNOWN", "VK_ERROR_FRAGMENTATION_EXT",
    )

    assertContains(
      sourceOf(wrapperFunction(function.copy(errorCodes = errors))),
      "@throws VulkanException with [VulkanResult.ErrorOutOfHostMemory] or [VulkanResult.ErrorDeviceLost]\n",
    )
  }

  @Test
  fun `the comment has the results that are returned`() {
    val waiting = function.copy(successCodes = listOf("VK_SUCCESS", "VK_TIMEOUT"))

    assertContains(
      sourceOf(WrapperFunction(waiting, emptyList(), "VulkanResult", emptyList())),
      "@return [VulkanResult.Success] or [VulkanResult.Timeout]\n",
    )
  }

  @Test
  fun `the comment has the objects that other threads must not use`() {
    val synchronizedObjects = listOf(
      "device",
      "maybe:pWrites[].dstSet",
      "all sname:VkQueue objects created from pname:device\n" +
        "ifdef::VK_KHR_queues[]\n  except some\nendif::VK_KHR_queues[]\n",
    )

    assertContains(
      sourceOf(wrapperFunction(function.copy(synchronizedObjects = synchronizedObjects))),
      " * Other threads must not use at the same time:\n" +
        " * - `device`\n" +
        " * - `writes[].dstSet`, in some cases\n" +
        " * - all `VkQueue` objects created from `device`\n" +
        " *\n",
    )
  }

  @Test
  fun `the comment of a waiting function says that it blocks`() {
    assertContains(
      sourceOf(wrapperFunction(function.copy(name = "vkQueueWaitIdle"))),
      " * It blocks the thread, and canceling a coroutine does not interrupt it.\n *\n",
    )
  }

  private fun wrapperFunction(function: VulkanFunction) =
    WrapperFunction(function, emptyList(), returnType = null, body = emptyList())

  private fun sourceOf(function: WrapperFunction): String = functionsSource(listOf(function), resultNames)
}
