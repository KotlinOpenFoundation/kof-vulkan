@file:OptIn(ExperimentalForeignApi::class, VulkanModuleApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.renderer

import io.github.kotlinopenfoundation.vulkan.cinterop.VK_PIPELINE_BIND_POINT_GRAPHICS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBufferVar
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDescriptorSetVar
import io.github.kotlinopenfoundation.vulkan.cinterop.VkPipelineLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanBufferUsageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDescriptorType
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanPipelineBindPoint
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanResult
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanShaderStageFlags
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanSharingMode
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateDescriptorSets
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkAllocateMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkBindBufferMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdBindDescriptorSets
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdBindVertexBuffers
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCmdDraw
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDescriptorPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreateDescriptorSetLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkCreatePipelineLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDescriptorPool
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyDescriptorSetLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDestroyPipelineLayout
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkDeviceWaitIdle
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkFreeMemory
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkGetBufferMemoryRequirements
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.vkUpdateDescriptorSets
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanCommandBufferHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDescriptorSetHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDeviceMemoryHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanPipelineLayoutHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.isSet
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.isValidated
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanBufferCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorBufferInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorPoolCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorPoolSize
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorSetAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorSetLayoutBinding
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDescriptorSetLayoutCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanMemoryAllocateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanPipelineLayoutCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanWriteDescriptorSet
import kotlinx.cinterop.CArrayPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.NativePlacement
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.ULongVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.set
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.measureTime

/** Set to measure the frames, which takes several seconds and is only meaningful for a release build. */
private const val BENCHMARK = "KOF_BENCHMARK"

private const val DRAW_COUNT = 1000
private const val WARMUP_FRAMES = 60
private const val MEASURED_FRAMES = 300
private const val BUFFER_SIZE = 256uL
private const val DISTINCT_OFFSETS = 4

/**
 * Compares the time for recording the same commands with the wrapper and with the C bindings.
 * The results are in `docs/wrapper-design.md`:
 *
 * ```
 * KOF_BENCHMARK=1 ./kotlin test -m kof-vulkan-swapchain-wrapper -v release --include-classes=*FrameLoopBenchmark
 * ```
 */
class FrameLoopBenchmark {

  @Test
  fun `the time for recording a frame is printed`() {
    if (!isSet(BENCHMARK)) return

    withRenderer { renderer ->
      check(!isValidated(renderer.device.physicalDevice.instance)) {
        "The validation layers would be measured too, disable them with VK_LOADER_LAYERS_DISABLE=*validation"
      }
      val resources = DrawResources(renderer.device)
      val wrapperTimes = mutableListOf<Duration>()
      val reusedListsTimes = mutableListOf<Duration>()
      val bindingsTimes = mutableListOf<Duration>()
      memScoped {
        val nativeResources = NativeDrawResources(this, resources)
        // in turn, so that both are measured under the same conditions
        repeat(WARMUP_FRAMES + MEASURED_FRAMES) {
          renderer.presentFrame { wrapperTimes += measureTime { drawWithWrapper(it, resources) } }
          renderer.presentFrame { reusedListsTimes += measureTime { drawWithReusedLists(it, resources) } }
          renderer.presentFrame { bindingsTimes += measureTime { drawWithBindings(it, nativeResources) } }
        }
      }
      report("wrapper", wrapperTimes)
      report("wrapper and reused lists", reusedListsTimes)
      report("C bindings", bindingsTimes)
      vkDeviceWaitIdle(renderer.device)
      resources.close()
    }
  }

  private fun TriangleRenderer.presentFrame(draw: (VulkanCommandBufferHandle) -> Unit) =
    assertEquals(listOf(VulkanResult.Success), renderFrame(draw))

  private fun report(name: String, times: List<Duration>) {
    val sorted = times.drop(WARMUP_FRAMES).sorted()
    val median = sorted[sorted.size / 2]
    val slow = sorted[sorted.size * 99 / 100]
    println("$DRAW_COUNT draws with the $name: median $median, 99th percentile $slow, maximum ${sorted.last()}")
  }

  private fun drawWithWrapper(commandBuffer: VulkanCommandBufferHandle, resources: DrawResources) {
    repeat(DRAW_COUNT) { index ->
      recordDraw(
        commandBuffer,
        resources.pipelineLayout,
        descriptorSets = listOf(resources.descriptorSet),
        dynamicOffsets = listOf(0u),
        buffers = listOf(resources.buffer, resources.buffer),
        offsets = listOf(0u, offsetOf(index)),
      )
    }
  }

  private fun drawWithReusedLists(commandBuffer: VulkanCommandBufferHandle, resources: DrawResources) {
    val descriptorSets = listOf(resources.descriptorSet)
    val dynamicOffsets = listOf(0u)
    val buffers = listOf(resources.buffer, resources.buffer)
    val offsets = List(DISTINCT_OFFSETS) { listOf(0u, offsetOf(it)) }
    repeat(DRAW_COUNT) { index ->
      recordDraw(
        commandBuffer,
        resources.pipelineLayout,
        descriptorSets,
        dynamicOffsets,
        buffers,
        offsets[index % DISTINCT_OFFSETS],
      )
    }
  }

  private fun recordDraw(
    commandBuffer: VulkanCommandBufferHandle,
    pipelineLayout: VulkanPipelineLayoutHandle,
    descriptorSets: List<VulkanDescriptorSetHandle>,
    dynamicOffsets: List<UInt>,
    buffers: List<VulkanBufferHandle>,
    offsets: List<ULong>,
  ) {
    vkCmdBindDescriptorSets(
      commandBuffer,
      VulkanPipelineBindPoint.Graphics,
      pipelineLayout,
      firstSet = 0u,
      descriptorSets,
      dynamicOffsets,
    )
    vkCmdBindVertexBuffers(commandBuffer, firstBinding = 0u, buffers, offsets)
    vkCmdDraw(commandBuffer, 3u, 1u, 0u, 0u)
  }

  private fun drawWithBindings(commandBuffer: VulkanCommandBufferHandle, resources: NativeDrawResources) {
    val native = commandBuffer.nativePointer
    val functions = commandBuffer.device.functions
    val bindDescriptorSets = checkNotNull(functions.vkCmdBindDescriptorSets)
    val bindVertexBuffers = checkNotNull(functions.vkCmdBindVertexBuffers)
    val draw = checkNotNull(functions.vkCmdDraw)
    repeat(DRAW_COUNT) { index ->
      bindDescriptorSets(
        native,
        VK_PIPELINE_BIND_POINT_GRAPHICS,
        resources.pipelineLayout,
        0u,
        1u,
        resources.descriptorSets,
        1u,
        resources.dynamicOffsets,
      )
      resources.offsets[1] = offsetOf(index)
      bindVertexBuffers(native, 0u, 2u, resources.buffers, resources.offsets)
      draw(native, 3u, 1u, 0u, 0u)
    }
  }
}

private fun offsetOf(index: Int): ULong = (index % DISTINCT_OFFSETS * Float.SIZE_BYTES).toULong()

/** What the draws bind, although the shaders do not use it. */
private class DrawResources(private val device: VulkanDeviceHandle) : AutoCloseable {

  val buffer: VulkanBufferHandle = vkCreateBuffer(
    device,
    VulkanBufferCreateInfo(
      size = BUFFER_SIZE,
      usage = VulkanBufferUsageFlags.VertexBuffer + VulkanBufferUsageFlags.UniformBuffer,
      sharingMode = VulkanSharingMode.Exclusive,
    ),
  )
  private val memory = allocateMemory()

  private val setLayout = vkCreateDescriptorSetLayout(
    device,
    VulkanDescriptorSetLayoutCreateInfo(
      bindings = listOf(
        VulkanDescriptorSetLayoutBinding(
          binding = 0u,
          descriptorType = VulkanDescriptorType.UniformBufferDynamic,
          descriptorCount = 1u,
          stageFlags = VulkanShaderStageFlags.Vertex,
        ),
      ),
    ),
  )
  val pipelineLayout: VulkanPipelineLayoutHandle =
    vkCreatePipelineLayout(device, VulkanPipelineLayoutCreateInfo(setLayouts = listOf(setLayout)))
  private val descriptorPool = vkCreateDescriptorPool(
    device,
    VulkanDescriptorPoolCreateInfo(
      maxSets = 1u,
      poolSizes = listOf(VulkanDescriptorPoolSize(VulkanDescriptorType.UniformBufferDynamic, 1u)),
    ),
  )
  val descriptorSet: VulkanDescriptorSetHandle =
    vkAllocateDescriptorSets(device, VulkanDescriptorSetAllocateInfo(descriptorPool, listOf(setLayout))).single()

  init {
    val write = VulkanWriteDescriptorSet.Buffers(
      dstSet = descriptorSet,
      dstBinding = 0u,
      dstArrayElement = 0u,
      descriptorType = VulkanDescriptorType.UniformBufferDynamic,
      bufferInfos = listOf(VulkanDescriptorBufferInfo(buffer, offset = 0u, range = 16u)),
    )
    vkUpdateDescriptorSets(device, descriptorWrites = listOf(write))
  }

  override fun close() {
    vkDestroyDescriptorPool(device, descriptorPool)
    vkDestroyPipelineLayout(device, pipelineLayout)
    vkDestroyDescriptorSetLayout(device, setLayout)
    vkDestroyBuffer(device, buffer)
    vkFreeMemory(device, memory)
  }

  private fun allocateMemory(): VulkanDeviceMemoryHandle {
    val requirements = vkGetBufferMemoryRequirements(device, buffer)
    val typeIndex = requirements.memoryTypeBits.countTrailingZeroBits().toUInt()
    val memory = vkAllocateMemory(device, VulkanMemoryAllocateInfo(requirements.size, typeIndex))
    vkBindBufferMemory(device, buffer, memory, memoryOffset = 0u)
    return memory
  }
}

/** The parameters as C arrays that are reused for all calls, which is the fastest way to use the bindings. */
private class NativeDrawResources(placement: NativePlacement, resources: DrawResources) {

  val pipelineLayout: VkPipelineLayout = resources.pipelineLayout.nativePointer
  val descriptorSets: CArrayPointer<VkDescriptorSetVar> = placement.allocArray(1)
  val dynamicOffsets: CArrayPointer<UIntVar> = placement.allocArray(1)
  val buffers: CArrayPointer<VkBufferVar> = placement.allocArray(2)
  val offsets: CArrayPointer<ULongVar> = placement.allocArray(2)

  init {
    descriptorSets[0] = resources.descriptorSet.nativePointer
    dynamicOffsets[0] = 0u
    repeat(2) { index ->
      buffers[index] = resources.buffer.nativePointer
      offsets[index] = 0u
    }
  }
}
