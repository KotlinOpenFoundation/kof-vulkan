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
    val constants = listOf(VulkanConstant("VK_FILTER_NEAREST", "1.0", null))
    val filter = VulkanEnum("VkFilter", "1.0", constants, isSigned = false)

    assertContains(reportOf(enumTypes = listOf(filter)), "enum VkFilter\n  Nearest = VK_FILTER_NEAREST\n")
  }

  @Test
  fun `handles are listed with their object type`() {
    val buffer = VulkanHandle("VkBuffer", "1.0", "VK_OBJECT_TYPE_BUFFER", isDispatchable = false)

    assertContains(reportOf(handles = listOf(buffer)), "handle VkBuffer: VK_OBJECT_TYPE_BUFFER\n")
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
    assertContains(reportOf(), "types without a wrapper\n  PFN_vkAllocationFunction\n")
  }

  @Test
  fun `functions are listed with their parameters and results`() {
    val function = WrapperFunction(
      VulkanFunction("vkReset", "1.0", "VkResult", emptyList(), emptyList()),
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

    assertContains(report, "constants written by hand\n  VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME\n")
    assertContains(report, "constants without a wrapper\n  VK_ATTACHMENT_UNUSED\n")
  }

  @Test
  fun `functions written by hand are listed`() {
    assertContains(reportOf(), "functions written by hand\n  vkCmdPushConstants\n")
  }

  @Test
  fun `functions are listed with what they need`() {
    val variants = listOf(
      VulkanFunctionVariant("vkTrim", setOf("VK_VERSION_1_1")),
      VulkanFunctionVariant("vkTrimKHR", setOf("VK_KHR_maintenance1", "VK_KHR_other")),
    )

    val function = VulkanFunction("vkTrim", "1.1", "void", listOf(VulkanMember("device", "VkDevice")), variants)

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
    enumTypes,
    handles,
    structs.toList(),
    coreStructs = structs.map { it.struct } + handWrittenStructs,
    loadedFunctions,
    functions,
    sourcesByClass = structs.associate { it.struct.wrapperName to source },
  )

  private fun structNamed(name: String, vararg properties: StructProperty, chain: VulkanChain? = null) = WrapperStruct(
    VulkanStruct(name, "1.0", isReturnedOnly = false, emptyList(), chain),
    properties.toList(),
    isReadable = false,
    extendedStructs = emptyList(),
  )
}
