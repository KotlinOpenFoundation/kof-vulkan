package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ApiReportTest {

  private val width = StructProperty("width", "UInt", null, emptyList(), null, null)
  private val height = StructProperty("height", "UInt", "0u", emptyList(), null, null)

  @Test
  fun `parameters are listed in their order with their default values`() {
    val report = reportOf(structNamed("VkExtent2D", width, height))

    assertContains(report, "struct VkExtent2D\n  width: UInt\n  height: UInt = 0u\n")
  }

  @Test
  fun `the type and the chain of a struct are listed`() {
    val chain = VulkanChain("VK_STRUCTURE_TYPE_INPUT", isExtensible = true)
    val report = reportOf(structNamed("VkInput", width, chain = chain))

    assertContains(
      report,
      "struct VkInput: VK_STRUCTURE_TYPE_INPUT\n  width: UInt\n  next: List<VulkanInputExtension> = emptyList()\n",
    )
  }

  @Test
  fun `functions for other modules are listed`() {
    val source = """
      |  @VulkanModuleApi
      |  override fun writeChainElement(scratch: ScratchBuffer) = TODO()
      |
      |@VulkanModuleApi
      |fun VulkanExtent2D.writeTo(native: VkExtent2D) {
      |}
      |
      |fun VulkanExtent2D.forApplications() {
      |}
      """.trimMargin()

    val report = reportOf(structNamed("VkExtent2D", width), source = source)

    assertContains(report, "  width: UInt\n  @VulkanModuleApi writeChainElement\n  @VulkanModuleApi writeTo\n\n")
  }

  @Test
  fun `constants are listed with their C names`() {
    val constants = listOf(VulkanConstant("VK_FILTER_NEAREST", VERSION_1_0, null))
    val filter = VulkanEnum("VkFilter", VERSION_1_0, constants, isSigned = false)

    assertContains(reportOf(enumTypes = listOf(filter)), "enum VkFilter\n  Nearest = VK_FILTER_NEAREST\n")
  }

  @Test
  fun `handles are listed with their object type`() {
    val buffer = VulkanHandle("VkBuffer", VERSION_1_0, "VK_OBJECT_TYPE_BUFFER", isDispatchable = false)

    assertContains(reportOf(handles = listOf(buffer)), "handle VkBuffer: VK_OBJECT_TYPE_BUFFER\n")
  }

  @Test
  fun `members that functions return are listed`() {
    assertContains(
      reportOf(structNamed("VkPresentInfoKHR")),
      "members left out, as functions return them\n  VkPresentInfoKHR.pResults\n",
    )
    assertFalse("members left out" in reportOf(structNamed("VkExtent2D", width)))
  }

  @Test
  fun `chains with structs that the wrapper does not have are listed`() {
    val input = structNamed("VkInput")
    val chain = VulkanChain("VK_STRUCTURE_TYPE_LIST", extendedStructs = listOf("VkInput", "VkSwapchainCreateInfoKHR"))
    val list = structNamed("VkList", chain = chain)

    assertContains(
      reportOf(input, list),
      "the wrapper does not have the extended struct\n  VkList in VkSwapchainCreateInfoKHR\n\n",
    )
  }

  @Test
  fun `chains of structs with hand-written classes are listed`() {
    val chain = VulkanChain("VK_STRUCTURE_TYPE_SHADER", extendedStructs = listOf("VkPipelineCreateInfoARM"))
    val shader = structNamed("VkShaderModuleCreateInfo", chain = chain).struct

    val report = reportOf(handWrittenStructs = listOf(shader))

    assertContains(report, "  VkShaderModuleCreateInfo in VkPipelineCreateInfoARM\n")
    assertFalse("struct VkShaderModuleCreateInfo" in report)
  }

  @Test
  fun `types that the wrapper does not have are listed`() {
    val report = reportOf()

    assertContains(report, "types written by hand\n  VkClearValue\n\n")
    assertContains(report, "types without a wrapper\n  VkStructureType\n\n")
  }

  @Test
  fun `functions are listed with their parameters and results`() {
    val function = WrapperFunction(
      VulkanFunction("vkReset", VERSION_1_0, "VkResult", emptyList(), emptyList()),
      listOf(FunctionParameter("device", "VulkanDeviceHandle"), FunctionParameter("count", "UInt", "0u")),
      returnType = "VulkanResult",
      body = emptyList(),
    )

    val report = reportOf(functions = listOf(function, function.copy(returnType = null, parameters = emptyList())))

    assertContains(
      report,
      "function vkReset: VulkanResult\n  device: VulkanDeviceHandle\n  count: UInt = 0u\n\nfunction vkReset\n",
    )
  }

  @Test
  fun `constants that belong to no enum are listed`() {
    val report = reportOf()

    assertContains(report, "constants written by hand\n  VK_WHOLE_SIZE\n\n")
    assertContains(report, "constants without a wrapper\n  VK_TRUE\n")
  }

  @Test
  fun `functions written by hand are listed`() {
    val parameters = listOf(VulkanMember("commandBuffer", "VkCommandBuffer"))
    val functions = listOf("vkCmdPushConstants", "vkCmdDraw").map { name ->
      VulkanFunction(name, VERSION_1_0, "void", parameters, variants = emptyList())
    }

    assertContains(reportOf(loadedFunctions = functions), "functions written by hand\n  vkCmdPushConstants\n\n")
  }

  @Test
  fun `functions are listed with what they need`() {
    val variants = listOf(
      VulkanFunctionVariant("vkTrim", setOf("VK_VERSION_1_1")),
      VulkanFunctionVariant("vkTrimKHR", setOf("VK_KHR_maintenance1", "VK_KHR_other")),
    )

    val parameters = listOf(VulkanMember("device", "VkDevice"))
    val function = VulkanFunction("vkTrim", CoreVersion("1.1"), "void", parameters, variants)

    val report = reportOf(loadedFunctions = listOf(function))

    assertContains(
      report,
      "functions in VulkanDeviceFunctions\n" +
        "  vkTrim: VK_VERSION_1_1 or vkTrimKHR with VK_KHR_maintenance1 + VK_KHR_other\n",
    )
  }

  @Test
  fun `the report does not depend on the order in the registry`() {
    val extent = structNamed("VkExtent2D", width, height)
    val offset = structNamed("VkOffset2D", width)

    assertEquals(reportOf(extent, offset), reportOf(offset, extent))
  }

  private fun reportOf(
    vararg structs: WrapperStruct,
    enumTypes: List<VulkanEnumType> = emptyList(),
    handles: List<VulkanHandle> = emptyList(),
    handWrittenStructs: List<VulkanStruct> = emptyList(),
    loadedFunctions: List<VulkanFunction> = emptyList(),
    functions: List<WrapperFunction> = emptyList(),
    source: String = "",
  ): String = apiReport(
    WrapperModule(
      VulkanFeature.Core,
      enumTypes,
      handles = handles,
      structs = structs.toList(),
      handWrittenStructs = handWrittenStructs,
      allStructs = structs.map { it.struct } + handWrittenStructs,
      loadedFunctions = loadedFunctions,
      functions = functions,
      typeNames = setOf("VkClearValue", "VkStructureType"),
      constantNames = setOf("VK_WHOLE_SIZE", "VK_TRUE"),
    ),
    sourcesByFile = structs.associate { it.struct.wrapperName to source },
  )

  private fun structNamed(name: String, vararg properties: StructProperty, chain: VulkanChain? = null) = WrapperStruct(
    VulkanStruct(name, VERSION_1_0, isReturnedOnly = false, emptyList(), chain),
    properties.toList(),
    isReadable = false,
    extendedStructs = emptyList(),
  )
}
