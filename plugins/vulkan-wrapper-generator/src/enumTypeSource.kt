package io.github.kotlinopenfoundation.vulkan.generator

/**
 * Returns the Kotlin source file with the inline value class for [type].
 *
 * @param namedType The same type with all constants whose names the class knows, also those of other modules.
 */
internal fun enumTypeSource(type: VulkanEnumType, namedType: VulkanEnumType = type): String {
  val packageName = "$WRAPPER_PACKAGE.enums"
  return when (type) {
    is VulkanEnum -> generatedFile(packageName, enumClassSource(type, constantNames(namedType)))
    is VulkanFlags -> generatedFile(
      packageName,
      flagsClassSource(type, constantNames(namedType)),
      imports = listOf("$WRAPPER_PACKAGE.VulkanModuleApi"),
      optIns = listOf("VulkanModuleApi"),
    )
  }
}

private fun enumClassSource(enum: VulkanEnum, namesByConstant: Map<String, String>): String {
  val className = enum.wrapperName
  val valueType = if (enum.isSigned) "Int" else "UInt"

  return """
    |/**
    | * The Vulkan enum ${referenceLink(enum.name)}.
    | *
    | * It can have values without a constant, e.g. those of extensions or of a newer driver.
    | *
    | * @param vulkanValue The value of the Vulkan constant.
    | * ${enum.origin.sinceTag}
    | */
    |inline value class $className(val vulkanValue: $valueType) {
    |
    |  /** Returns the name of the constant, or the number of a value without a constant. */
    |  override fun toString(): String = when (vulkanValue) {
    |${nameBranches(namesByConstant)}
    |    else -> "$className(${'$'}vulkanValue)"
    |  }
    |
    |  companion object {
    |${constantProperties(enum, namesByConstant).joinToString("\n\n")}
    |  }
    |}""".trimMargin()
}

private fun flagsClassSource(flags: VulkanFlags, namesByConstant: Map<String, String>): String {
  val className = flags.wrapperName
  val valueType = if (flags.is64Bit) "ULong" else "UInt"
  val valueAsULong = if (flags.is64Bit) "vulkanValue" else "vulkanValue.toULong()"

  val emptyFlags = "    /** No flags. */\n    val None: $className get() = $className(0u)"
  val properties = constantProperties(flags, namesByConstant).let { properties ->
    if ("None" in namesByConstant.values) properties else listOf(emptyFlags) + properties
  }

  return """
    |/**
    | * The Vulkan flags ${referenceLink(flags.name)}.
    | *
    | * They can contain flags without a constant, e.g. those of extensions or of a newer driver.
    | *
    | * @param vulkanValue The combined values of the Vulkan constants.
    | * ${flags.origin.sinceTag}
    | */
    |inline value class $className(val vulkanValue: $valueType) {
    |
    |  operator fun plus(flags: $className): $className = $className(vulkanValue or flags.vulkanValue)
    |
    |  operator fun minus(flags: $className): $className = $className(vulkanValue and flags.vulkanValue.inv())
    |
    |  /** Returns whether all of the [flags] are set. */
    |  operator fun contains(flags: $className): Boolean = (vulkanValue and flags.vulkanValue) == flags.vulkanValue
    |
    |  /** Returns the names of the flags, and the numbers of flags without a constant. */
    |  override fun toString(): String = flagNames($valueAsULong, ::nameOf)
    |
    |  companion object {
    |${properties.joinToString("\n\n")}
    |
    |${nameFunction(flags, namesByConstant)}
    |  }
    |}""".trimMargin()
}

private fun nameFunction(flags: VulkanFlags, namesByConstant: Map<String, String>): String {
  if (namesByConstant.isEmpty()) return "    private fun nameOf(@Suppress(\"unused\") value: ULong): String? = null"

  val value = if (flags.is64Bit) "value" else "value.toUInt()"
  return """
    |    private fun nameOf(value: ULong): String? = when ($value) {
    |${nameBranches(namesByConstant).prependIndent("  ")}
    |      else -> null
    |    }""".trimMargin()
}

private fun nameBranches(namesByConstant: Map<String, String>): String =
  namesByConstant.entries.joinToString("\n") { (constant, name) -> "    $constant -> \"$name\"" }

/**
 * Returns the Kotlin source file with the constants that the module of an extension adds to the [types] of the core.
 *
 * @param types The types with all constants, by which the names are checked.
 */
internal fun addedConstantsSource(types: List<VulkanEnumType>, feature: VulkanFeature): String {
  val properties = types.flatMap { type ->
    val namesByConstant = constantNames(type)
    type.constants.filter { it.isOf(feature) }.map { constant ->
      val name = "${type.wrapperName}.Companion.${namesByConstant.getValue(constant.name)}"
      """
        |${constantDocumentation(constant, type).trimIndent()}
        |val $name: ${type.wrapperName}
        |  get() = ${type.wrapperName}(${constant.name})""".trimMargin()
    }
  }
  return generatedFile("$WRAPPER_PACKAGE.enums", properties.joinToString("\n\n"))
}

private fun constantProperties(type: VulkanEnumType, namesByConstant: Map<String, String>): List<String> =
  type.constants.map { constant ->
    val declaration = "val ${namesByConstant.getValue(constant.name)}: ${type.wrapperName}"
    "${constantDocumentation(constant, type)}\n    $declaration get() = ${type.wrapperName}(${constant.name})"
  }

private fun constantDocumentation(constant: VulkanConstant, type: VulkanEnumType): String {
  val description = listOfNotNull("`${constant.name}`", constant.comment?.let(::escapedForKDoc)).joinToString(": ")
  if (constant.origin == type.origin) return "    /** $description */"

  return """
    |    /**
    |     * $description
    |     *
    |     * ${constant.origin.sinceTag}
    |     */""".trimMargin()
}
