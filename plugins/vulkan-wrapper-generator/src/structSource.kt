package io.github.kotlinopenfoundation.vulkan.generator

/**
 * Returns the Kotlin source file with the data class for [struct] and the functions that copy it from and to C.
 *
 * All structs can be read, as extensions also return structs that the core only passes to Vulkan.
 */
internal fun structSource(struct: VulkanStruct, properties: List<StructProperty>): String {
  val declarations = listOfNotNull(
    dataClass(struct, properties),
    writeFunction(struct, properties).takeUnless { struct.isReturnedOnly },
    readFunction(struct, properties),
  )
  return generatedFile(
    packageName = "$WRAPPER_PACKAGE.structs",
    imports = listOf(
      "$WRAPPER_PACKAGE.VulkanModuleApi",
      "$WRAPPER_PACKAGE.VulkanNativeInterop",
      "$WRAPPER_PACKAGE.enums.*",
      "$WRAPPER_PACKAGE.handles.*",
      "$WRAPPER_PACKAGE.indices.*",
    ),
    optIns = listOf("VulkanModuleApi", "VulkanNativeInterop"),
    declarations = declarations.joinToString("\n\n"),
  )
}

private fun dataClass(struct: VulkanStruct, properties: List<StructProperty>): String {
  val origin = if (struct.isReturnedOnly) "\n * It is only returned by Vulkan." else ""
  val comments = properties.filter { it.comment != null }
    .joinToString("") { " * @param ${it.name} ${escapedForKDoc(it.comment.orEmpty())}\n" }
  val parameters = properties.joinToString("\n") { property ->
    val defaultValue = property.defaultValue?.let { " = $it" }.orEmpty()
    "  val ${property.name}: ${property.type}$defaultValue,"
  }

  return """
    |/**
    | * The Vulkan struct ${referenceLink(struct.name)}.$origin
    | *
    |$comments * @since Vulkan ${struct.sinceVersion}
    | */
    |data class ${struct.wrapperName}(
    |$parameters
    |)""".trimMargin()
}

private fun writeFunction(struct: VulkanStruct, properties: List<StructProperty>): String = """
  |@VulkanModuleApi
  |fun ${struct.wrapperName}.writeTo(native: ${struct.name}) {
  |${properties.joinToString("\n") { "  ${it.writeStatement}" }}
  |}""".trimMargin()

private fun readFunction(struct: VulkanStruct, properties: List<StructProperty>): String = """
  |@VulkanModuleApi
  |fun ${struct.name}.read(): ${struct.wrapperName} = ${struct.wrapperName}(
  |${properties.joinToString("\n") { "  ${it.name} = ${it.readExpression}," }}
  |)""".trimMargin()
