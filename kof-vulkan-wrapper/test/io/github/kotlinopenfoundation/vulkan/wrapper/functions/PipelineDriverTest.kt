package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanApiVersion
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanFrontFace
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineBindPoint
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineCreateFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPolygonMode
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPrimitiveTopology
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineCacheHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.indices.VulkanSubpassIndex
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.queueFamily
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.submitCommands
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.withDevice
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanCommandPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanComputePipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanGraphicsPipelineCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPhysicalDeviceVulkan13Features
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineCacheCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineInputAssemblyStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineLayoutCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineRasterizationStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineRenderingCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineShaderStageCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineVertexInputStateCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPushConstantRange
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanShaderModuleCreateInfo
import kotlin.test.Test
import kotlin.test.assertEquals

private const val GL_COMPUTE = 5u
private const val VERTEX = 0u

/** Uses the driver of the machine, and is skipped if there is none. */
class PipelineDriverTest {

  @Test
  fun `a real driver runs a compute pipeline`() {
    val features = VulkanPhysicalDeviceVulkan13Features(synchronization2 = true, pipelineCreationCacheControl = true)
    withDevice(VulkanApiVersion.V1_3, features) { device ->
      val localSize = uintArrayOf(0x0006_0010u, 1u, 17u, 1u, 1u, 1u)
      val module = vkCreateShaderModule(device, emptyShader(GL_COMPUTE, executionMode = localSize))
      val constants = VulkanPushConstantRange(VulkanShaderStageFlags.Compute, offset = 0u, size = 4u)
      val layout =
        vkCreatePipelineLayout(device, VulkanPipelineLayoutCreateInfo(pushConstantRanges = listOf(constants)))
      val cache = vkCreatePipelineCache(device, VulkanPipelineCacheCreateInfo())
      val stage = VulkanPipelineShaderStageCreateInfo(
        stage = VulkanShaderStageFlags.Compute,
        module = module,
        name = "main",
      )
      val createInfo = VulkanComputePipelineCreateInfo(stage = stage, layout = layout)

      val pipelines = vkCreateComputePipelines(device, cache, listOf(createInfo, createInfo))
      assertEquals(2, pipelines.toSet().size)
      checkCacheData(device, cache)

      // whether the driver can return a pipeline without compiling it depends on the driver
      val withoutCompiling = createInfo.copy(flags = VulkanPipelineCreateFlags.FailOnPipelineCompileRequired)
      val cachedPipelines = vkCreateComputePipelinesOrNulls(device, cache, listOf(withoutCompiling))
      assertEquals(1, cachedPipelines.size)

      val commandPool = vkCreateCommandPool(device, VulkanCommandPoolCreateInfo(queueFamilyIndex = queueFamily))
      submitCommands(device, commandPool) { commandBuffer ->
        vkCmdBindPipeline(commandBuffer, VulkanPipelineBindPoint.Compute, pipelines.first())
        vkCmdPushConstants(commandBuffer, layout, VulkanShaderStageFlags.Compute, offset = 0u, values = ByteArray(4))
        vkCmdDispatch(commandBuffer, groupCountX = 1u, groupCountY = 1u, groupCountZ = 1u)
      }

      vkDestroyCommandPool(device, commandPool)
      (pipelines + cachedPipelines).forEach { vkDestroyPipeline(device, it) }
      vkDestroyPipelineCache(device, cache)
      vkDestroyPipelineLayout(device, layout)
      vkDestroyShaderModule(device, module)
    }
  }

  private fun checkCacheData(device: VulkanDeviceHandle, cache: VulkanPipelineCacheHandle) {
    val data = vkGetPipelineCacheData(device, cache)
    // the data starts with the size of its header, which Vulkan defines
    assertEquals(32, data.first())

    val copy = vkCreatePipelineCache(device, VulkanPipelineCacheCreateInfo(initialData = data))
    vkDestroyPipelineCache(device, copy)
  }

  @Test
  fun `a real driver creates a graphics pipeline`() {
    val features = VulkanPhysicalDeviceVulkan13Features(dynamicRendering = true)
    withDevice(VulkanApiVersion.V1_3, features) { device ->
      val module = vkCreateShaderModule(device, emptyShader(VERTEX, executionMode = uintArrayOf()))
      val layout = vkCreatePipelineLayout(device, VulkanPipelineLayoutCreateInfo())
      val stage = VulkanPipelineShaderStageCreateInfo(
        stage = VulkanShaderStageFlags.Vertex,
        module = module,
        name = "main",
      )
      // without rasterization, neither the states after it nor a fragment shader are needed
      val createInfo = VulkanGraphicsPipelineCreateInfo(
        stages = listOf(stage),
        vertexInputState = VulkanPipelineVertexInputStateCreateInfo(),
        inputAssemblyState =
          VulkanPipelineInputAssemblyStateCreateInfo(topology = VulkanPrimitiveTopology.TriangleList),
        rasterizationState = VulkanPipelineRasterizationStateCreateInfo(
          rasterizerDiscardEnable = true,
          polygonMode = VulkanPolygonMode.Fill,
          frontFace = VulkanFrontFace.CounterClockwise,
        ),
        layout = layout,
        subpass = VulkanSubpassIndex(0u),
        next = listOf(VulkanPipelineRenderingCreateInfo()),
      )

      val pipeline = vkCreateGraphicsPipelines(device, createInfos = listOf(createInfo)).single()

      vkDestroyPipeline(device, pipeline)
      vkDestroyPipelineLayout(device, layout)
      vkDestroyShaderModule(device, module)
    }
  }

  /**
   * Returns the SPIR-V code of a shader with an empty function `main`.
   *
   * @param executionMode The instruction for the entry point, or no words if the shader needs none.
   */
  private fun emptyShader(executionModel: UInt, executionMode: UIntArray) = VulkanShaderModuleCreateInfo(
    code = uintArrayOf(
      0x0723_0203u, 0x0001_0000u, 0u, 5u, 0u, // header: magic number, version 1.0, generator, number of ids, schema
      0x0002_0011u, 1u, // OpCapability Shader
      0x0003_000Eu, 0u, 1u, // OpMemoryModel Logical GLSL450
      0x0005_000Fu, executionModel, 1u, 0x6E69_616Du, 0u, // OpEntryPoint %1 "main"
    ) + executionMode + uintArrayOf(
      0x0002_0013u, 2u, // %2 = OpTypeVoid
      0x0003_0021u, 3u, 2u, // %3 = OpTypeFunction %2
      0x0005_0036u, 2u, 1u, 0u, 3u, // %1 = OpFunction %2 None %3
      0x0002_00F8u, 4u, // OpLabel
      0x0001_00FDu, // OpReturn
      0x0001_0038u, // OpFunctionEnd
    ),
  )
}
