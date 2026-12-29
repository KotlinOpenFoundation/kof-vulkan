package io.github.kotlinopenfoundation.vulkan.generator

/**
 * Returns the Kotlin source file with the data class for [struct] and the functions that copy it from and to C.
 *
 * All structs without pointers and unions can be read, as extensions also return structs that the core only passes
 * to Vulkan.
 */
internal fun structSource(struct: VulkanStruct, properties: List<StructProperty>): String {
  val isReadable = properties.all { it.readExpression != null }
  check(isReadable || !struct.isReturnedOnly) { "${struct.name} is returned by Vulkan, but cannot be read" }
  val declarations = listOfNotNull(
    dataClass(struct, properties),
    if (struct.isReturnedOnly) null else writeFunction(struct, properties),
    if (isReadable) readFunction(struct, properties) else null,
  )
  return generatedFile(
    packageName = "$WRAPPER_PACKAGE.structs",
    imports = listOf(
      "$WRAPPER_PACKAGE.*",
      "$WRAPPER_PACKAGE.enums.*",
      "$WRAPPER_PACKAGE.handles.*",
      "$WRAPPER_PACKAGE.indices.*",
      "$WRAPPER_PACKAGE.memory.*",
      "kotlinx.cinterop.get",
      "kotlinx.cinterop.set",
      "kotlinx.cinterop.value",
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
    |)""".trimMargin() + if (properties.any { it.isArray }) " {\n\n${equalityFunctions(struct, properties)}\n}" else ""
}

/** The functions of a data class compare arrays by identity. */
private fun equalityFunctions(struct: VulkanStruct, properties: List<StructProperty>): String {
  val comparisons = properties.joinToString(" &&\n      ") { property ->
    val name = property.name
    if (property.isArray) "$name.contentEquals(other.$name)" else "$name == other.$name"
  }
  val hashCodes = properties.joinToString { if (it.isArray) "${it.name}.contentHashCode()" else it.name }

  return """
    |  override fun equals(other: Any?): Boolean =
    |    other is ${struct.wrapperName} &&
    |      $comparisons
    |
    |  override fun hashCode(): Int = listOf($hashCodes).hashCode()""".trimMargin()
}

private fun writeFunction(struct: VulkanStruct, properties: List<StructProperty>): String = """
  |@VulkanModuleApi
  |fun ${struct.wrapperName}.writeTo(native: ${struct.name}, scratch: ScratchBuffer) {
  |${properties.flatMap { it.writeStatements }.joinToString("\n") { "  $it" }}
  |}""".trimMargin()

private fun readFunction(struct: VulkanStruct, properties: List<StructProperty>): String = """
  |@VulkanModuleApi
  |fun ${struct.name}.read(): ${struct.wrapperName} = ${struct.wrapperName}(
  |${properties.joinToString("\n") { "  ${it.name} = ${it.readExpression}," }}
  |)""".trimMargin()
