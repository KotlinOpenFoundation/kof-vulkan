package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

private val device = VulkanMember("device", "VkDevice")
private val commandBuffer = VulkanMember("commandBuffer", "VkCommandBuffer")
private val allocator = VulkanMember("pAllocator", "VkAllocationCallbacks", isPointer = true, isOptional = true)

class FunctionMapperTest {

  private val cullMode =
    VulkanFlags("VkCullModeFlags", VERSION_1_0, emptyList(), is64Bit = false, bitsName = "VkCullModeFlagBits")

  private val handles =
    listOf("VkInstance", "VkPhysicalDevice", "VkDevice", "VkQueue", "VkCommandBuffer").map { handle(it, true) } +
      listOf("VkBuffer", "VkFence").map { handle(it, false) }

  private val structs = listOf(
    struct("VkExtent2D", VulkanMember("width", "uint32_t")),
    struct("VkBufferCreateInfo", VulkanMember("size", "VkDeviceSize")),
    struct("VkAllocateInfo", VulkanMember("bufferCount", "uint32_t")),
    struct("VkGroup", VulkanMember("index", "uint32_t")).copy(
      chain = VulkanChain("VK_STRUCTURE_TYPE_GROUP", isFilledByVulkan = true),
    ),
    struct("VkProperties2", VulkanMember("limit", "uint32_t")).copy(
      chain = VulkanChain("VK_STRUCTURE_TYPE_PROPERTIES_2", isFilledByVulkan = true, isExtensible = true),
    ),
  )

  private val mapper =
    FunctionMapper(VulkanFeature.Core, StructMemberMapper(listOf(cullMode), handles, structs), structs)

  @Test
  fun `a function without a result calls the pointer of the table`() {
    val function = map("vkCmdDraw", commandBuffer, VulkanMember("vertexCount", "uint32_t"))

    assertNull(function.returnType)
    assertEquals(
      listOf(
        FunctionParameter("commandBuffer", "VulkanCommandBufferHandle"),
        FunctionParameter("vertexCount", "UInt"),
      ),
      function.parameters,
    )
    assertEquals(
      """
      val functions = commandBuffer.device.functions
      val function = functions.vkCmdDraw ?: functions.source.notAvailable("vkCmdDraw")
      function(commandBuffer.nativePointer, vertexCount)
      """.trimIndent(),
      function.source,
    )
  }

  @Test
  fun `functions without a handle have the loader as first parameter`() {
    val function = map("vkUseLayer", VulkanMember("layer", "uint32_t"))

    assertEquals(listOf("loader: VulkanLoader", "layer: UInt"), function.parameters.map { it.declaration })
    assertContains(function.source, "val functions = loader.functions\n")
    assertContains(function.source, "function(layer)")
  }

  @Test
  fun `a created object is returned and the allocator is not exposed`() {
    val function = mapWithResult(
      "vkCreateBuffer",
      device,
      VulkanMember("pCreateInfo", "VkBufferCreateInfo", isPointer = true),
      allocator,
      output("pBuffer", "VkBuffer"),
    )

    assertEquals("VulkanBufferHandle", function.returnType)
    assertEquals(
      listOf("device: VulkanDeviceHandle", "createInfo: VulkanBufferCreateInfo"),
      function.parameters.map { it.declaration },
    )
    assertEquals(
      """
      val functions = device.functions
      val function = functions.vkCreateBuffer ?: functions.source.notAvailable("vkCreateBuffer")
      return withScratchBuffer { scratch ->
        val nativeCreateInfo = scratch.writeVariable<VkBufferCreateInfo> { createInfo.writeTo(it, scratch) }
        val nativeBuffer = scratch.alloc<VkBufferVar>()
        checkResult("vkCreateBuffer", function(
          device.nativePointer,
          nativeCreateInfo,
          null,
          nativeBuffer.ptr,
        ))
        VulkanBufferHandle(checkNotNull(nativeBuffer.value) { "Vulkan returned no pBuffer in vkCreateBuffer" })
      }
      """.trimIndent(),
      function.source,
    )
  }

  @Test
  fun `a dispatchable handle is created with its parent`() {
    val function = map("vkGetDeviceQueue", device, output("pQueue", "VkQueue"))

    assertEquals("VulkanQueueHandle", function.returnType)
    assertContains(
      function.source,
      "VulkanQueueHandle(checkNotNull(nativeQueue.value) { \"vkGetDeviceQueue returned no queue\" }, device)",
    )
  }

  @Test
  fun `a result with several success codes is returned after errors are thrown`() {
    val function = mapper.wrapperFunctionOf(
      function("vkWait", "VkResult", device).copy(successCodes = listOf("VK_SUCCESS", "VK_TIMEOUT")),
    )

    assertEquals("VulkanResult", function.returnType)
    assertContains(
      function.source,
      """
      val result = function(device.nativePointer)
      checkResult("vkWait", result)
      return VulkanResult(result)
      """.trimIndent(),
    )
  }

  @Test
  fun `a result that can only be a success is checked but not returned`() {
    val function = mapWithResult("vkDeviceWaitIdle", device)

    assertNull(function.returnType)
    assertContains(function.source, "\ncheckResult(\"vkDeviceWaitIdle\", function(device.nativePointer))")
  }

  @Test
  fun `a number as result is returned`() {
    val function = mapper.wrapperFunctionOf(function("vkGetAddress", "VkDeviceAddress", device))

    assertEquals("ULong", function.returnType)
    assertContains(function.source, "return function(device.nativePointer)")
  }

  @Test
  fun `the size of a list is not a parameter`() {
    val function = map(
      "vkResetFences",
      device,
      VulkanMember("fenceCount", "uint32_t"),
      list("pFences", "VkFence", "fenceCount"),
    )

    assertEquals(
      listOf("device: VulkanDeviceHandle", "fences: List<VulkanFenceHandle>"),
      function.parameters.map { it.declaration },
    )
    assertContains(
      function.source,
      "  val fencesSize = fences.size\n" +
        "  function(\n" +
        "    device.nativePointer,\n" +
        "    fencesSize.toUInt(),\n" +
        "    scratch.writeList(fences, fencesSize) { value, variable -> variable.value = value.nativePointer },\n",
    )
  }

  @Test
  fun `a list with an optional size is empty by default`() {
    val function = map(
      "vkCopy",
      device,
      VulkanMember("extentCount", "uint32_t", isOptional = true),
      list("pExtents", "VkExtent2D", "extentCount"),
    )

    assertEquals("extents: List<VulkanExtent2D> = emptyList()", function.parameters.last().declaration)
    assertContains(function.source, "{ value, variable -> value.writeTo(variable, scratch) }")
  }

  @Test
  fun `lists with the same size are checked`() {
    val function = map(
      "vkCmdBind",
      commandBuffer,
      VulkanMember("bindingCount", "uint32_t"),
      list("pBuffers", "VkBuffer", "bindingCount"),
      list("pOffsets", "VkDeviceSize", "bindingCount"),
      list("pSizes", "VkDeviceSize", "bindingCount").copy(isOptional = true),
    )

    assertEquals("sizes: List<ULong> = emptyList()", function.parameters.last().declaration)
    assertContains(
      function.source,
      "require(offsetsSize == buffersSize) { \"vkCmdBind got \$offsetsSize offsets, but \$buffersSize buffers\" }",
    )
    assertContains(function.source, "require(sizesSize == 0 || sizesSize == buffersSize) {")
  }

  @Test
  fun `an array of fixed size is a data class`() {
    val function = map(
      "vkCmdSetBlendConstants",
      commandBuffer,
      VulkanMember("blendConstants", "float", arraySize = "2"),
    )

    assertEquals("blendConstants: VulkanBlendConstants", function.parameters.last().declaration)
    assertContains(
      function.source,
      "  val nativeBlendConstants = scratch.allocArray<FloatVar>(2)\n" +
        "  nativeBlendConstants[0] = blendConstants.component1()\n" +
        "  nativeBlendConstants[1] = blendConstants.component2()\n" +
        "  function(commandBuffer.nativePointer, nativeBlendConstants)\n",
    )
  }

  @Test
  fun `optional parameters have a default value except for objects to destroy and required ones`() {
    val fence = VulkanMember("fence", "VkFence", isOptional = true)
    val flags = VulkanMember("cullMode", "VkCullModeFlags", isOptional = true)

    assertEquals("fence: VulkanFenceHandle? = null", map("vkSubmit", device, fence).lastParameter)
    assertEquals("fence: VulkanFenceHandle?", map("vkDestroyFence", device, fence).lastParameter)
    assertEquals(
      "cullMode: VulkanCullModeFlags = VulkanCullModeFlags.None",
      map("vkCmdSetAny", commandBuffer, flags).lastParameter,
    )
    assertEquals("cullMode: VulkanCullModeFlags", map("vkCmdSetCullMode", commandBuffer, flags).lastParameter)
  }

  @Test
  fun `an optional text is written only if there is one`() {
    val name = VulkanMember("pName", "char", isPointer = true, length = "null-terminated")

    val optional = map("vkUse", device, name.copy(isOptional = true))
    assertEquals("name: String? = null", optional.lastParameter)
    assertContains(optional.source, "name?.let { scratch.writeString(it) }")

    val required = map("vkUse", device, name)
    assertEquals("name: String", required.lastParameter)
    assertContains(required.source, "function(device.nativePointer, scratch.writeString(name))")
  }

  @Test
  fun `a list whose size a struct contains is returned`() {
    val function = mapWithResult(
      "vkAllocate",
      device,
      VulkanMember("pAllocateInfo", "VkAllocateInfo", isPointer = true),
      output("pBuffers", "VkBuffer").copy(length = "pAllocateInfo->bufferCount"),
    )

    assertEquals("List<VulkanBufferHandle>", function.returnType)
    assertContains(function.source, "val nativeBuffersSize = nativeAllocateInfo.pointed.bufferCount\n")
    assertContains(function.source, "val nativeBuffers = scratch.allocateList<VkBufferVar>(nativeBuffersSize)\n")
    assertContains(function.source, "nativeBuffers.readList(nativeBuffersSize) { array, index -> VulkanBufferHandle(")
  }

  @Test
  fun `a list whose size Vulkan returns is enumerated`() {
    val instance = VulkanMember("instance", "VkInstance")
    val function = mapWithResult(
      "vkEnumeratePhysicalDevices",
      instance,
      output("pCount", "uint32_t"),
      output("pDevices", "VkPhysicalDevice").copy(length = "pCount"),
    )

    assertEquals("List<VulkanPhysicalDeviceHandle>", function.returnType)
    assertEquals(listOf("instance: VulkanInstanceHandle"), function.parameters.map { it.declaration })
    assertContains(function.source, "return enumerate<VkPhysicalDeviceVar, _>(\n  \"vkEnumeratePhysicalDevices\",\n")
    assertContains(function.source, "      instance.nativePointer,\n      count,\n      elements,\n")
    assertFalse("VK_SUCCESS" in function.source)
    assertFalse("withScratchBuffer" in function.source)
  }

  @Test
  fun `the elements of an enumeration without a result are prepared`() {
    val function = map(
      "vkGetGroups",
      device,
      output("pCount", "uint32_t"),
      output("pGroups", "VkGroup").copy(length = "pCount"),
    )

    assertContains(function.source, "    )\n    VK_SUCCESS\n  },\n")
    assertContains(function.source, "prepare = { element, scratch -> element.prepareForReading(scratch) },\n")
    assertContains(function.source, "read = { it.read() },\n")
  }

  @Test
  fun `the caller names the structs in the chain of the result`() {
    val function = map("vkGetProperties2", device, output("pProperties", "VkProperties2"))

    assertEquals("VulkanProperties2", function.returnType)
    assertEquals("vararg next: VulkanChainKey<VulkanProperties2Extension>", function.lastParameter)
    assertContains(
      function.source,
      """
        val nativeProperties = scratch.alloc<VkProperties2>()
        nativeProperties.prepareForReading(scratch, next.asList())
        function(device.nativePointer, nativeProperties.ptr)
        if (scratch.allocateLists(next.asList(), nativeProperties.pNext)) {
          function(device.nativePointer, nativeProperties.ptr)
        }
        nativeProperties.read(next.asList())
      """.trimEnd().replaceIndent("  "),
    )
  }

  @Test
  fun `functions that the generator does not support are rejected`() {
    val unsupported = listOf(
      function("vkPush", "void", device, VulkanMember("pData", "void", isPointer = true)),
      function("vkGetTwo", "void", device, output("pFirst", "VkFence"), output("pSecond", "VkBuffer")),
      function("vkGetFunction", "PFN_vkVoidFunction", device),
      function("vkGetBoth", "uint32_t", device, output("pFence", "VkFence")),
      function("vkTryCreate", "VkResult", device, output("pFence", "VkFence"))
        .copy(successCodes = listOf("VK_SUCCESS", "VK_TIMEOUT")),
    )

    unsupported.forEach { function ->
      val failure = assertFailsWith<IllegalStateException>(function.name) { mapper.wrapperFunctionOf(function) }
      assertContains(failure.message.orEmpty(), function.name)
    }
  }

  private val WrapperFunction.source: String get() = body.joinToString("\n")

  private val WrapperFunction.lastParameter: String get() = parameters.last().declaration

  private fun map(name: String, vararg parameters: VulkanMember) =
    mapper.wrapperFunctionOf(function(name, "void", *parameters))

  private fun mapWithResult(name: String, vararg parameters: VulkanMember) =
    mapper.wrapperFunctionOf(function(name, "VkResult", *parameters).copy(successCodes = listOf("VK_SUCCESS")))

  private fun function(name: String, returnType: String, vararg parameters: VulkanMember) =
    VulkanFunction(name, VERSION_1_0, returnType, parameters.toList(), variants = emptyList())

  private fun output(name: String, typeName: String) =
    VulkanMember(name, typeName, isPointer = true, isWrittenByVulkan = true)

  private fun list(name: String, typeName: String, length: String) =
    VulkanMember(name, typeName, isPointer = true, length = length)

  private fun handle(name: String, isDispatchable: Boolean) =
    VulkanHandle(name, VERSION_1_0, "VK_OBJECT", isDispatchable)

  private fun struct(name: String, vararg members: VulkanMember) =
    VulkanStruct(name, VERSION_1_0, isReturnedOnly = false, members.toList())
}
