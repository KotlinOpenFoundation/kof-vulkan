package io.github.kotlinopenfoundation.vulkan.generator

private const val NATIVE_CHAIN = "CPointer<VkBaseOutStructure>"

/**
 * Returns the Kotlin source file with the class for [struct] and the functions that copy it from and to C.
 *
 * @param properties The properties except the chain.
 * @param isReadable Whether the C struct can be converted to Kotlin.
 * @param extendedStructs The structs that can have this one in their chain.
 */
internal fun structSource(
  struct: VulkanStruct,
  properties: List<StructProperty>,
  isReadable: Boolean,
  extendedStructs: List<VulkanStruct> = emptyList(),
): String {
  check(isReadable || !struct.isReturnedOnly) { "${struct.name} is returned by Vulkan, but cannot be read" }
  val inputStructs = extendedStructs.filter { !it.isReturnedOnly }.map { it.name }
  check(!struct.isReturnedOnly || inputStructs.isEmpty()) {
    "${struct.name} is only returned by Vulkan, but extends $inputStructs, which are passed to Vulkan"
  }

  val declarations = listOfNotNull(
    dataClass(struct, properties, isReadable, extendedStructs),
    if (struct.isReturnedOnly) null else writeFunction(struct, properties),
    if (isReadable && struct.chain != null) prepareFunction(struct, struct.chain) else null,
    allocateFunction(struct, properties),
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
      "kotlinx.cinterop.COpaquePointer",
      "kotlinx.cinterop.CPointer",
      "kotlinx.cinterop.get",
      "kotlinx.cinterop.pointed",
      "kotlinx.cinterop.reinterpret",
      "kotlinx.cinterop.set",
      "kotlinx.cinterop.value",
    ),
    optIns = listOf("VulkanModuleApi", "VulkanNativeInterop"),
    declarations = declarations.joinToString("\n\n"),
  )
}

private fun dataClass(
  struct: VulkanStruct,
  properties: List<StructProperty>,
  isReadable: Boolean,
  extendedStructs: List<VulkanStruct>,
): String {
  val origin = if (struct.isReturnedOnly) "\n * It is only returned by Vulkan." else ""
  val allProperties = allProperties(struct, properties)
  val comments = allProperties.filter { it.comment != null }
    .joinToString("") { " * @param ${it.name} ${escapedForKDoc(it.comment.orEmpty())}\n" }
  val parameters = allProperties.joinToString("\n") { property ->
    val defaultValue = property.defaultValue?.let { " = $it" }.orEmpty()
    val annotation = if (property.isNativePointer) "@property:VulkanNativeInterop " else ""
    "  ${annotation}val ${property.name}: ${property.type}$defaultValue,"
  }
  val hasNativePointer = allProperties.any { it.isNativePointer }
  // copy() of a data class would accept another pointer without the opt-in
  val classKeyword = if (hasNativePointer) "class" else "data class"
  val constructor = if (hasNativePointer) " @VulkanNativeInterop constructor(" else "("
  val supertypes = extendedStructs.joinToString { it.extensionInterface }
  val inheritance = if (supertypes.isEmpty()) "" else " : $supertypes"

  val members = classMembers(struct, properties, isReadable, extendedStructs)
  val body = if (members.isEmpty()) "" else " {\n\n${members.joinToString("\n\n").indented()}\n}"

  return """
    |/**
    | * The Vulkan struct ${referenceLink(struct.name)}.$origin
    | *
    |$comments * ${struct.origin.sinceTag}
    | */
    |$classKeyword ${struct.wrapperName}$constructor
    |$parameters
    |)$inheritance$body""".trimMargin()
}

private fun classMembers(
  struct: VulkanStruct,
  properties: List<StructProperty>,
  isReadable: Boolean,
  extendedStructs: List<VulkanStruct>,
): List<String> {
  val allProperties = allProperties(struct, properties)
  val hasNativePointer = allProperties.any { it.isNativePointer }
  return listOfNotNull(
    if (hasNativePointer || allProperties.any { it.isArray }) equalityFunctions(struct, allProperties) else null,
    if (hasNativePointer) textFunction(struct, allProperties) else null,
    if (isReadable && struct.chain?.isExtensible == true) chainAccessFunction(struct) else null,
    if (extendedStructs.any { !it.isReturnedOnly }) chainElementFunction(struct) else null,
    if (isReadable && extendedStructs.any { it.chain?.isFilledByVulkan == true }) {
      chainKey(struct, properties)
    } else {
      null
    },
  )
}

/** Returns the [properties] followed by the chain, if there are structs for it. */
internal fun allProperties(struct: VulkanStruct, properties: List<StructProperty>): List<StructProperty> =
  properties + listOfNotNull(chainProperty(struct))

/** Returns `null` if no struct can be in the chain. */
private fun chainProperty(struct: VulkanStruct): StructProperty? {
  if (struct.chain?.isExtensible != true) return null

  val comment =
    if (struct.isReturnedOnly) "The structs that were queried with this one" else "Structs that extend this one"
  return StructProperty(
    name = "next",
    type = "List<${struct.extensionInterface}>",
    defaultValue = if (struct.isReturnedOnly) null else "emptyList()",
    writeStatements = listOf("native.pNext = scratch.writeChain(next)"),
    readExpression = "readChain(keys, pNext)",
    comment = comment,
  )
}

/** The functions of a data class compare arrays by identity. */
private fun equalityFunctions(struct: VulkanStruct, properties: List<StructProperty>): String {
  val comparisons = properties.joinToString(" &&\n    ") { property ->
    val name = property.name
    if (property.isArray) "$name.contentEquals(other.$name)" else "$name == other.$name"
  }
  val hashCodes = properties.joinToString { if (it.isArray) "${it.name}.contentHashCode()" else it.name }

  return """
    |override fun equals(other: Any?): Boolean =
    |  other is ${struct.wrapperName} &&
    |    $comparisons
    |
    |override fun hashCode(): Int = listOf($hashCodes).hashCode()""".trimMargin()
}

private fun textFunction(struct: VulkanStruct, properties: List<StructProperty>): String {
  val values = properties.joinToString { "${it.name}=$${it.name}" }
  return "override fun toString(): String = \"${struct.wrapperName}($values)\""
}

private fun chainAccessFunction(struct: VulkanStruct): String = """
  |/** Returns the struct that was queried with the [key], which is the name of its class. */
  |operator fun <T : ${struct.extensionInterface}> get(key: VulkanChainKey<T>): T = next.structOf(key)""".trimMargin()

private fun chainElementFunction(struct: VulkanStruct): String = """
  |@VulkanModuleApi
  |override fun writeChainElement(scratch: ScratchBuffer): $NATIVE_CHAIN =
  |  scratch.writeVariable<${struct.name}> { writeTo(it, scratch) }.reinterpret()""".trimMargin()

private fun chainKey(struct: VulkanStruct, properties: List<StructProperty>): String {
  val listAllocation = if (properties.none { it.allocateStatement != null }) "" else """
    |  @VulkanModuleApi
    |  override fun allocateLists(native: $NATIVE_CHAIN, scratch: ScratchBuffer): Boolean {
    |    native.reinterpret<${struct.name}>().pointed.allocateLists(scratch)
    |    return true
    |  }
    |
    |""".trimMargin()

  return """
    |companion object : VulkanChainKey<${struct.wrapperName}> {
    |
    |  @VulkanModuleApi
    |  override fun allocate(scratch: ScratchBuffer): $NATIVE_CHAIN =
    |    scratch.writeVariable<${struct.name}> { it.prepareForReading(scratch) }.reinterpret()
    |
    |$listAllocation  @VulkanModuleApi
    |  override fun read(native: $NATIVE_CHAIN): ${struct.wrapperName} =
    |    native.reinterpret<${struct.name}>().pointed.read()
    |
    |  @VulkanModuleApi
    |  override fun findIn(structs: List<Any>): ${struct.wrapperName}? =
    |    structs.firstNotNullOfOrNull { it as? ${struct.wrapperName} }
    |
    |  override fun toString(): String = "${struct.wrapperName}"
    |}""".trimMargin()
}

private fun writeFunction(struct: VulkanStruct, properties: List<StructProperty>): String {
  val typeStatement = struct.chain?.let { "native.sType = ${it.structureType}" }
  val statements = listOfNotNull(typeStatement) +
    allProperties(struct, properties).flatMap { it.writeStatements }

  return """
    |@VulkanModuleApi
    |fun ${struct.wrapperName}.writeTo(native: ${struct.name}, scratch: ScratchBuffer) {
    |${statements.joinToString("\n") { "  $it" }}
    |}""".trimMargin()
}

private fun prepareFunction(struct: VulkanStruct, chain: VulkanChain): String {
  val parameters = listOf("scratch: ScratchBuffer") + keysParameter(struct)
  val statements = listOfNotNull(
    "sType = ${chain.structureType}",
    if (chain.isExtensible) "pNext = scratch.allocateChain(keys)" else null,
  )
  return """
    |/** Prepares a zeroed struct for being filled by Vulkan. */
    |@VulkanModuleApi
    |fun ${struct.name}.prepareForReading(${parameters.joinToString()}) {
    |${statements.joinToString("\n") { "  $it" }}
    |}""".trimMargin()
}

/** Returns `null` if the struct has no lists that Vulkan fills. */
private fun allocateFunction(struct: VulkanStruct, properties: List<StructProperty>): String? {
  val statements = properties.mapNotNull { it.allocateStatement }
  if (statements.isEmpty()) return null

  return """
    |/** Allocates the lists, after Vulkan returned their sizes. */
    |@VulkanModuleApi
    |fun ${struct.name}.allocateLists(scratch: ScratchBuffer) {
    |${statements.joinToString("\n") { "  $it" }}
    |}""".trimMargin()
}

private fun readFunction(struct: VulkanStruct, properties: List<StructProperty>): String = """
  |@VulkanModuleApi
  |fun ${struct.name}.read(${keysParameter(struct).joinToString()}): ${struct.wrapperName} = ${struct.wrapperName}(
  |${allProperties(struct, properties).joinToString("\n") { "  ${it.name} = ${it.readExpression}," }}
  |)""".trimMargin()

/** The parameter for the structs to query, or no parameter if the struct cannot have any in its chain. */
private fun keysParameter(struct: VulkanStruct): List<String> =
  if (struct.chain?.isExtensible == true) {
    listOf("keys: List<VulkanChainKey<${struct.extensionInterface}>> = emptyList()")
  } else {
    emptyList()
  }
