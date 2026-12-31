package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StructMemberMapperTest {

  private val layout = VulkanEnum(
    "VkImageLayout",
    VERSION_1_0,
    listOf(VulkanConstant("VK_IMAGE_LAYOUT_UNDEFINED", VERSION_1_0, null)),
    isSigned = false,
  )
  private val sampleCount =
    VulkanFlags("VkSampleCountFlags", VERSION_1_0, emptyList(), is64Bit = false, bitsName = "VkSampleCountFlagBits")
  private val buffer = VulkanHandle("VkBuffer", VERSION_1_0, "VK_OBJECT_TYPE_BUFFER", isDispatchable = false)
  private val queue = VulkanHandle("VkQueue", VERSION_1_0, "VK_OBJECT_TYPE_QUEUE", isDispatchable = true)
  private val extent = struct("VkExtent2D", VulkanMember("width", "uint32_t"))

  private val mapper = mapperFor(extent)

  @Test
  fun `a number keeps its value`() {
    val property = propertyOf(VulkanMember("size", "VkDeviceSize"))

    assertEquals(StructProperty("size", "ULong", null, listOf("native.size = size"), "size", null), property)
  }

  @Test
  fun `an optional number has the default zero`() {
    assertEquals("0u", propertyOf(VulkanMember("count", "uint32_t", isOptional = true)).defaultValue)
  }

  @Test
  fun `a boolean is false by default`() {
    val property = propertyOf(VulkanMember("enable", "VkBool32"))

    val expected = StructProperty(
      "enable", "Boolean", "false", listOf("native.enable = if (enable) 1u else 0u"), "enable != 0u", null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `an enum is converted to its value class`() {
    val property = propertyOf(VulkanMember("layout", "VkImageLayout"))

    val expected = StructProperty(
      "layout", "VulkanImageLayout", null, listOf("native.layout = layout.vulkanValue"), "VulkanImageLayout(layout)",
      null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `a single flag has the type of all flags`() {
    assertEquals("VulkanSampleCountFlags", propertyOf(VulkanMember("samples", "VkSampleCountFlagBits")).type)
  }

  @Test
  fun `optional flags are empty by default`() {
    val property = propertyOf(VulkanMember("samples", "VkSampleCountFlags", isOptional = true))

    assertEquals("VulkanSampleCountFlags.None", property.defaultValue)
  }

  @Test
  fun `an optional enum without a rule is rejected`() {
    assertFailsWith<IllegalStateException> {
      propertyOf(VulkanMember("layout", "VkImageLayout", isOptional = true))
    }
  }

  @Test
  fun `a handle must not be null`() {
    val property = propertyOf(VulkanMember("buffer", "VkBuffer"))

    assertEquals("VulkanBufferHandle", property.type)
    assertNull(property.defaultValue)
    assertEquals(listOf("native.buffer = buffer.nativePointer"), property.writeStatements)
    assertEquals(
      "VulkanBufferHandle(checkNotNull(buffer) { \"Vulkan returned no buffer in VkOuter\" })",
      property.readExpression,
    )
  }

  @Test
  fun `an optional handle is nullable`() {
    val property = propertyOf(VulkanMember("buffer", "VkBuffer", isOptional = true))

    val expected = StructProperty(
      "buffer", "VulkanBufferHandle?", "null", listOf("native.buffer = buffer?.nativePointer"),
      "buffer?.let(::VulkanBufferHandle)", null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `a handle with own rules needs a decision whether it is nullable`() {
    assertFailsWith<IllegalStateException> { propertyOf(VulkanMember("buffer", "VkBuffer", hasOwnRules = true)) }
  }

  @Test
  fun `handles in a list are nullable only if the elements are optional`() {
    val count = VulkanMember("count", "uint32_t")
    val list = VulkanMember("pBuffers", "VkBuffer", isPointer = true, length = "count", isOptional = true)

    val required = propertiesOf(count, list).single()
    val optional = propertiesOf(count, list.copy(isOptional = false, areElementsOptional = true)).single()

    assertEquals("List<VulkanBufferHandle>", required.type)
    assertEquals("List<VulkanBufferHandle?>", optional.type)
    assertNull(optional.defaultValue)
    assertContains(optional.writeStatements.last(), "variable.value = value?.nativePointer")
  }

  @Test
  fun `a list of handles with own rules needs a decision whether they are nullable`() {
    val count = VulkanMember("count", "uint32_t")
    val list = VulkanMember("pBuffers", "VkBuffer", isPointer = true, length = "count", hasOwnRules = true)

    assertFailsWith<IllegalStateException> { propertiesOf(count, list) }
  }

  @Test
  fun `a struct in a struct is copied in place`() {
    val property = propertyOf(VulkanMember("extent", "VkExtent2D"))

    val expected = StructProperty(
      "extent", "VulkanExtent2D", null, listOf("extent.writeTo(native.extent, scratch)"), "extent.read()", null,
    )
    assertEquals(expected, property)
  }

  @Test
  fun `the rules of the generator apply to their members`() {
    val dependency = struct(
      "VkSubpassDependency",
      VulkanMember("srcSubpass", "uint32_t"),
      VulkanMember("srcStageMask", "VkSampleCountFlags", isOptional = true),
    )
    val image = struct("VkDescriptorImageInfo", VulkanMember("imageLayout", "VkImageLayout", hasOwnRules = true))

    val (subpass, stageMask) = mapper.propertiesOf(dependency)

    assertEquals("VulkanSubpassIndex", subpass.type)
    assertNull(stageMask.defaultValue)
    assertEquals("VulkanImageLayout.Undefined", mapper.propertiesOf(image).single().defaultValue)
  }

  @Test
  fun `structs returned by Vulkan have no default values`() {
    val returned = struct("VkReturned", VulkanMember("supported", "VkBool32")).copy(isReturnedOnly = true)

    assertNull(mapper.propertiesOf(returned).single().defaultValue)
  }

  @Test
  fun `a list replaces the pointer and its count`() {
    val properties = propertiesOf(
      VulkanMember("layoutCount", "uint32_t"),
      VulkanMember("pLayouts", "VkImageLayout", isPointer = true, length = "layoutCount"),
    )

    val expected = StructProperty(
      name = "layouts",
      type = "List<VulkanImageLayout>",
      defaultValue = null,
      writeStatements = listOf(
        "val layoutsSize = layouts.size",
        "native.layoutCount = layoutsSize.toUInt()",
        "native.pLayouts = scratch.writeList(layouts, layoutsSize) " +
          "{ value, variable -> variable.value = value.vulkanValue }",
      ),
      readExpression = null,
      comment = null,
    )
    assertEquals(listOf(expected), properties)
  }

  @Test
  fun `a list with an optional count is empty by default`() {
    val property = propertiesOf(
      VulkanMember("extentCount", "uint32_t", isOptional = true),
      VulkanMember("pExtents", "VkExtent2D", isPointer = true, length = "extentCount"),
    ).single()

    assertEquals("emptyList()", property.defaultValue)
    assertContains(property.writeStatements.last(), "value.writeTo(variable, scratch)")
  }

  @Test
  fun `lists with the same count must have the same size`() {
    val (_, second, third) = propertiesOf(
      VulkanMember("count", "uint32_t"),
      VulkanMember("pFirst", "uint32_t", isPointer = true, length = "count"),
      VulkanMember("pSecond", "uint32_t", isPointer = true, length = "count"),
      VulkanMember("pThird", "uint32_t", isPointer = true, length = "count", isOptional = true),
    )

    assertContains(second.writeStatements[1], "require(secondSize == firstSize)")
    assertContains(third.writeStatements[1], "require(thirdSize == 0 || thirdSize == firstSize)")
  }

  @Test
  fun `a count with a rule stays a property`() {
    val binding = struct(
      "VkDescriptorSetLayoutBinding",
      VulkanMember("descriptorCount", "uint32_t", isOptional = true),
      VulkanMember("pBuffers", "VkBuffer", isPointer = true, length = "descriptorCount", isOptional = true),
    )

    val (count, buffers) = mapper.propertiesOf(binding)

    assertEquals("descriptorCount", count.name)
    assertNull(count.defaultValue)
    assertContains(buffers.writeStatements[1], "require(buffersSize == 0 || buffersSize == descriptorCount.toInt())")
  }

  @Test
  fun `bytes are an array`() {
    val property = propertiesOf(
      VulkanMember("dataSize", "size_t"),
      VulkanMember("pData", "void", isPointer = true, length = "dataSize"),
    ).single()

    assertTrue(property.isArray)
    assertEquals(
      listOf(
        "val dataSize = data.size",
        "native.dataSize = dataSize.toULong()",
        "native.pData = scratch.writeBytes(data)",
      ),
      property.writeStatements,
    )
  }

  @Test
  fun `bytes with the count of another list must have the same size`() {
    val (first, second) = propertiesOf(
      VulkanMember("size", "size_t"),
      VulkanMember("pFirst", "void", isPointer = true, length = "size"),
      VulkanMember("pSecond", "void", isPointer = true, length = "size"),
    )

    assertEquals("native.size = firstSize.toULong()", first.writeStatements[1])
    assertContains(second.writeStatements[1], "require(secondSize == firstSize)")
  }

  @Test
  fun `a list with a rule can only be left out in the case of the rule`() {
    val framebuffer = struct(
      "VkFramebufferCreateInfo",
      VulkanMember("attachmentCount", "uint32_t", isOptional = true),
      VulkanMember("pAttachments", "VkBuffer", isPointer = true, length = "attachmentCount", hasOwnRules = true),
    )

    val (_, attachments) = mapper.propertiesOf(framebuffer)

    assertContains(
      attachments.writeStatements[1],
      "require((attachmentsSize == 0 && VulkanFramebufferCreateFlags.Imageless in flags) || " +
        "attachmentsSize == attachmentCount.toInt())",
    )
    assertEquals("Can only be left out with the flag `Imageless`", attachments.comment)
  }

  @Test
  fun `an additional comment follows that of the registry`() {
    val comment = "Load operation for stencil data"
    val member = VulkanMember("stencilLoadOp", "VkImageLayout", comment = comment)
    val attachment = struct("VkAttachmentDescription", member)
    val loadOp = layout.copy(constants = listOf(VulkanConstant("VK_ATTACHMENT_LOAD_OP_LOAD", VERSION_1_0, null)))
    val mapper = StructMemberMapper(listOf(loadOp), emptyList(), listOf(attachment))

    assertContains(mapper.propertiesOf(attachment).single().comment.orEmpty(), "$comment; The default `Load` is not")
  }

  @Test
  fun `a comment of the registry that is wrong is replaced`() {
    val member = VulkanMember("currentExtent", "VkExtent2D", comment = "Current size, (0, 0) if undefined")
    val comment = mapper.propertiesOf(struct("VkSurfaceCapabilitiesKHR", member)).single().comment.orEmpty()

    assertContains(comment, "no swapchain can be created while it is (0, 0)")
    assertFalse("undefined" in comment)
  }

  @Test
  fun `an optional pointer to a struct is nullable`() {
    val property = propertyOf(VulkanMember("pExtent", "VkExtent2D", isPointer = true, isOptional = true))

    assertEquals("extent", property.name)
    assertEquals("VulkanExtent2D?", property.type)
    assertEquals("null", property.defaultValue)
  }

  @Test
  fun `data without a size is a native pointer`() {
    val property = propertyOf(VulkanMember("pHostPointer", "void", isPointer = true, isWrittenByVulkan = true))

    assertTrue(property.isNativePointer)
    assertEquals(listOf("native.pHostPointer = hostPointer"), property.writeStatements)
    assertNull(property.readExpression)
  }

  @Test
  fun `a list filled by Vulkan is allocated with the returned size`() {
    val returned = struct(
      "VkReturned",
      VulkanMember("layoutCount", "uint32_t", isOptional = true),
      VulkanMember("pLayouts", "VkImageLayout", isPointer = true, length = "layoutCount", isWrittenByVulkan = true),
    )

    val property = mapper.propertiesOf(returned.copy(isReturnedOnly = true)).single()

    val expected = StructProperty(
      name = "layouts",
      type = "List<VulkanImageLayout>",
      defaultValue = null,
      writeStatements = emptyList(),
      readExpression = "pLayouts.readList(layoutCount) { array, index -> VulkanImageLayout(array[index]) }",
      comment = null,
      allocateStatement = "pLayouts = scratch.allocateList(layoutCount)",
    )
    assertEquals(expected, property)
  }

  @Test
  fun `the size of a list can depend on another property`() {
    val state = struct(
      "VkPipelineMultisampleStateCreateInfo",
      VulkanMember("rasterizationSamples", "VkSampleCountFlagBits"),
      VulkanMember("pSampleMask", "VkSampleMask", isPointer = true, length = "latexmath", isOptional = true),
    )

    val (_, sampleMask) = mapper.propertiesOf(state)

    assertEquals("emptyList()", sampleMask.defaultValue)
    assertContains(
      sampleMask.writeStatements[1],
      "require(sampleMaskSize == 0 || sampleMaskSize == (rasterizationSamples.vulkanValue.toInt() + 31) / 32)",
    )
  }

  @Test
  fun `a struct with a hand-written class can be in others`() {
    val property = propertiesOf(
      VulkanMember("writeCount", "uint32_t"),
      VulkanMember("pWrites", "VkWriteDescriptorSet", isPointer = true, length = "writeCount"),
    ).single()

    assertEquals("List<VulkanWriteDescriptorSet>", property.type)
    assertContains(property.writeStatements.last(), "value.writeTo(variable, scratch)")
  }

  @Test
  fun `a pointer to a required struct is not nullable`() {
    val property = propertyOf(VulkanMember("pExtent", "VkExtent2D", isPointer = true))

    assertEquals("VulkanExtent2D", property.type)
    assertNull(property.defaultValue)
    val expected = "native.pExtent = extent.let " +
      "{ value -> scratch.writeVariable { variable -> value.writeTo(variable, scratch) } }"
    assertEquals(listOf(expected), property.writeStatements)
  }

  @Test
  fun `an optional pointer to a number is a nullable number`() {
    val property = propertyOf(VulkanMember("pIndex", "uint32_t", isPointer = true, isOptional = true))

    assertEquals("UInt?", property.type)
    assertEquals("null", property.defaultValue)
    assertContains(property.writeStatements.single(), "variable.value = value")
  }

  @Test
  fun `text for Vulkan is copied to a C string`() {
    val required = propertyOf(VulkanMember("pName", "char", isPointer = true, length = "null-terminated"))
    val optional =
      propertyOf(VulkanMember("pName", "char", isPointer = true, length = "null-terminated", isOptional = true))

    assertEquals("String", required.type)
    assertEquals(listOf("native.pName = scratch.writeString(name)"), required.writeStatements)
    assertEquals("String?", optional.type)
    assertEquals(listOf("native.pName = name?.let { scratch.writeString(it) }"), optional.writeStatements)
  }

  @Test
  fun `a list of text has a C string for each element`() {
    val property = propertiesOf(
      VulkanMember("nameCount", "uint32_t"),
      VulkanMember("ppNames", "char", isPointer = true, length = "nameCount"),
    ).single()

    assertEquals("names", property.name)
    assertEquals("List<String>", property.type)
    assertContains(property.writeStatements.last(), "variable.value = scratch.writeString(value)")
  }

  @Test
  fun `dispatchable handles are written but not read`() {
    val property = propertyOf(VulkanMember("queue", "VkQueue"))

    assertEquals(listOf("native.queue = queue.nativePointer"), property.writeStatements)
    assertNull(property.readExpression)
  }

  @Test
  fun `a returned struct that cannot be read is not supported`() {
    val returned = struct("VkReturned", VulkanMember("queue", "VkQueue")).copy(isReturnedOnly = true)

    assertFalse(mapper.isSupported(returned))
  }

  @Test
  fun `a struct is readable unless Vulkan never fills its chain`() {
    assertTrue(mapper.isReadable(extent))
    assertTrue(mapper.isReadable(extent.copy(chain = VulkanChain("VK_STRUCTURE_TYPE", isFilledByVulkan = true))))
    assertFalse(mapper.isReadable(extent.copy(chain = VulkanChain("VK_STRUCTURE_TYPE", isFilledByVulkan = false))))
  }

  @Test
  fun `text of a returned struct is read up to the size of its array`() {
    val name = VulkanMember("name", "char", arraySize = "VK_NAME_SIZE", length = "null-terminated")
    val property = mapper.propertiesOf(struct("VkReturned", name).copy(isReturnedOnly = true)).single()

    assertEquals("String", property.type)
    assertEquals("name.readString(VK_NAME_SIZE.toInt())", property.readExpression)
  }

  @Test
  fun `only the valid elements of an array with a count are read`() {
    val returned = struct(
      "VkReturned",
      VulkanMember("extentCount", "uint32_t"),
      VulkanMember("extents", "VkExtent2D", arraySize = "VK_MAX_EXTENTS", length = "extentCount"),
    )

    val property = mapper.propertiesOf(returned.copy(isReturnedOnly = true)).single()

    assertEquals("List<VulkanExtent2D>", property.type)
    assertEquals("List(extentCount.toInt()) { index -> extents[index].read() }", property.readExpression)
  }

  @Test
  fun `a long array of fixed size is read as a list`() {
    val mask = VulkanMember("presentMask", "uint32_t", arraySize = "VK_MAX_DEVICE_GROUP_SIZE")
    val returned = struct("VkDeviceGroupPresentCapabilitiesKHR", mask).copy(isReturnedOnly = true)

    val property = mapper.propertiesOf(returned).single()

    assertEquals("List<UInt>", property.type)
    assertEquals("List(VK_MAX_DEVICE_GROUP_SIZE.toInt()) { index -> presentMask[index] }", property.readExpression)
  }

  @Test
  fun `a member for the results of a function is no property`() {
    val present = struct(
      "VkPresentInfoKHR",
      VulkanMember("swapchainCount", "uint32_t"),
      VulkanMember("pImageIndices", "uint32_t", isPointer = true, length = "swapchainCount"),
      VulkanMember("pResults", "VkImageLayout", isPointer = true, length = "swapchainCount", isWrittenByVulkan = true),
    )

    assertTrue(mapper.isSupported(present))
    assertEquals(listOf("imageIndices"), mapper.propertiesOf(present).map { it.name })
  }

  @Test
  fun `an array of fixed size has the class of its rule`() {
    val blit = struct("VkImageBlit", VulkanMember("srcOffsets", "VkExtent2D", arraySize = "2"))

    val property = mapper.propertiesOf(blit).single()

    assertEquals("VulkanBlitOffsets", property.type)
    assertEquals("VulkanBlitOffsets(srcOffsets[0].read(), srcOffsets[1].read())", property.readExpression)
    assertEquals("srcOffsets.component2().writeTo(native.srcOffsets[1], scratch)", property.writeStatements[1])
  }

  @Test
  fun `a UUID has the class of its rule`() {
    val uuid = VulkanMember("pipelineCacheUUID", "uint8_t", arraySize = "VK_UUID_SIZE")
    val returned = struct("VkPhysicalDeviceProperties", uuid).copy(isReturnedOnly = true)

    val property = mapper.propertiesOf(returned).single()

    assertEquals("VulkanPipelineCacheUuid", property.type)
    assertEquals("VulkanPipelineCacheUuid(pipelineCacheUUID.readUuid())", property.readExpression)
  }

  @Test
  fun `a LUID is read as a number`() {
    val luid = VulkanMember("deviceLUID", "uint8_t", arraySize = "VK_LUID_SIZE")
    val returned = struct("VkPhysicalDeviceIDProperties", luid).copy(isReturnedOnly = true)

    assertEquals("VulkanDeviceLuid(deviceLUID.readLuid())", mapper.propertiesOf(returned).single().readExpression)
  }

  @Test
  fun `a default value can be a Kotlin expression`() {
    val application = struct("VkApplicationInfo", VulkanMember("engineVersion", "uint32_t"))

    assertEquals("0u", mapper.propertiesOf(application).single().defaultValue)
  }

  @Test
  fun `an array of fixed size without a rule is rejected`() {
    assertFailsWith<IllegalStateException> { propertyOf(VulkanMember("values", "uint32_t", arraySize = "2")) }
  }

  @Test
  fun `a union is written but not read`() {
    val property = propertyOf(VulkanMember("clearValue", "VkClearValue"))

    assertEquals("VulkanClearValue", property.type)
    assertEquals(listOf("clearValue.writeTo(native.clearValue, scratch)"), property.writeStatements)
    assertNull(property.readExpression)
  }

  @Test
  fun `results in structs for Vulkan, numbers of unknown size and unknown types are not supported`() {
    val unsupported = listOf(
      VulkanMember("pResult", "VkImageLayout", isPointer = true, isWrittenByVulkan = true),
      VulkanMember("pCode", "uint32_t", isPointer = true, length = "latexmath"),
      VulkanMember("pointer", "uint32_t", isPointer = true),
      VulkanMember("callback", "PFN_vkFreeFunction"),
    )

    unsupported.forEach { assertFalse(mapper.isSupported(struct("VkOuter", it)), it.name) }
  }

  @Test
  fun `arrays that can only be read are not supported in structs for Vulkan`() {
    val list = struct(
      "VkKey",
      VulkanMember("keySize", "uint32_t"),
      VulkanMember("key", "uint8_t", arraySize = "VK_MAX_KEY_SIZE", length = "keySize"),
    )
    val identifier =
      struct("VkPhysicalDeviceIDProperties", VulkanMember("deviceUUID", "uint8_t", arraySize = "VK_UUID_SIZE"))

    listOf(list, identifier).forEach { struct ->
      assertFalse(mapper.isSupported(struct), struct.name)
      assertTrue(mapper.isSupported(struct.copy(isReturnedOnly = true)), struct.name)
    }
  }

  @Test
  fun `a struct is supported only if its nested structs are`() {
    val unsupported = struct("VkInner", VulkanMember("pointer", "uint32_t", isPointer = true))
    val mapper = mapperFor(extent, unsupported)

    assertTrue(mapper.isSupported(struct("VkOuter", VulkanMember("extent", "VkExtent2D"))))
    assertFalse(mapper.isSupported(struct("VkOuter", VulkanMember("inner", "VkInner"))))
  }

  @Test
  fun `a rule for an unknown member is rejected`() {
    assertFailsWith<IllegalStateException> { checkMemberRules(membersByKey(listOf(extent), emptyList())) }
  }

  @Test
  fun `an index without a Kotlin type is rejected`() {
    listOf("dstQueueFamilyIndex", "pQueueFamilyIndices", "subpass", "depthInputAttachmentIndex").forEach { name ->
      val struct = struct("VkOuter", VulkanMember(name, "uint32_t"))

      assertFailsWith<IllegalStateException>(name) { checkIndexMembers(membersByKey(listOf(struct), emptyList())) }
    }
  }

  @Test
  fun `counts of indices and indices with a Kotlin type are accepted`() {
    val structs = listOf(
      struct("VkOuter", VulkanMember("queueFamilyIndexCount", "uint32_t"), VulkanMember("subpassCount", "uint32_t")),
      struct("VkSubpassDependency", VulkanMember("srcSubpass", "uint32_t")),
    )

    checkIndexMembers(membersByKey(structs, emptyList()))
  }

  @Test
  fun `an index as parameter needs a Kotlin type too`() {
    val index = VulkanMember("queueFamilyIndex", "uint32_t")
    val function = VulkanFunction("vkGetDeviceQueue", VERSION_1_0, "void", listOf(index), emptyList())

    checkIndexMembers(membersByKey(emptyList(), listOf(function)))
    val failure = assertFailsWith<IllegalStateException> {
      checkIndexMembers(membersByKey(emptyList(), listOf(function.copy(name = "vkGetNewQueue"))))
    }
    assertContains(failure.message.orEmpty(), "[vkGetNewQueue.queueFamilyIndex]")
  }

  private fun propertyOf(member: VulkanMember): StructProperty = propertiesOf(member).single()

  private fun propertiesOf(vararg members: VulkanMember): List<StructProperty> =
    mapper.propertiesOf(struct("VkOuter", *members))

  private fun mapperFor(vararg structs: VulkanStruct) =
    StructMemberMapper(listOf(layout, sampleCount), listOf(buffer, queue), structs.toList())

  private fun struct(name: String, vararg members: VulkanMember) =
    VulkanStruct(name, VERSION_1_0, isReturnedOnly = false, members.toList())
}
