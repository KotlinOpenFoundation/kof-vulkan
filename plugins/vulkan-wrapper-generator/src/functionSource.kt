package io.github.kotlinopenfoundation.vulkan.generator

/** Errors that every function can return, so they are not documented. */
private val generalErrors = setOf("VK_ERROR_UNKNOWN", "VK_ERROR_VALIDATION_FAILED")

/** A name with the markup of the specification, e.g. `sname:VkQueue` or `pname:device`. */
private val markedName = Regex("\\b[sp]name:(\\w+)")

/** A part of a text that only applies to an extension. */
private val extensionText = Regex("\\s*ifdef::.*endif::\\S*", RegexOption.DOT_MATCHES_ALL)

/**
 * Returns the Kotlin source file with the [functions].
 *
 * @param resultNames The names of the constants of `VulkanResult` by their C names.
 */
internal fun functionsSource(functions: List<WrapperFunction>, resultNames: Map<String, String>): String =
  generatedFile(
    packageName = "$WRAPPER_PACKAGE.functions",
    imports = listOf(
      "$WRAPPER_PACKAGE.*",
      "$WRAPPER_PACKAGE.enums.*",
      "$WRAPPER_PACKAGE.handles.*",
      "$WRAPPER_PACKAGE.indices.*",
      "$WRAPPER_PACKAGE.loader.*",
      "$WRAPPER_PACKAGE.memory.*",
      "$WRAPPER_PACKAGE.structs.*",
      "kotlinx.cinterop.FloatVar",
      "kotlinx.cinterop.UIntVar",
      "kotlinx.cinterop.ULongVar",
      "kotlinx.cinterop.alloc",
      "kotlinx.cinterop.allocArray",
      "kotlinx.cinterop.get",
      "kotlinx.cinterop.invoke",
      "kotlinx.cinterop.pointed",
      "kotlinx.cinterop.ptr",
      "kotlinx.cinterop.set",
      "kotlinx.cinterop.value",
    ),
    optIns = listOf("VulkanModuleApi", "VulkanNativeInterop"),
    // a result that is not used is a lost object or an unnoticed timeout
    fileAnnotations = listOf("MustUseReturnValues"),
    declarations = functions.joinToString("\n\n") { functionSource(it, resultNames) },
  )

private fun functionSource(wrapperFunction: WrapperFunction, resultNames: Map<String, String>): String {
  val parameters = wrapperFunction.parameters.joinToString("\n") { "  ${it.declaration}," }
  val returnType = wrapperFunction.returnType?.let { ": $it" }.orEmpty()

  return """
    |${functionComment(wrapperFunction, resultNames)}
    |fun ${wrapperFunction.function.name}(
    |$parameters
    |)$returnType {
    |${wrapperFunction.body.joinToString("\n").indented()}
    |}""".trimMargin()
}

internal val FunctionParameter.declaration: String
  get() {
    val modifier = if (isVararg) "vararg " else ""
    return "$modifier$name: $type" + defaultValue?.let { " = $it" }.orEmpty()
  }

private fun functionComment(wrapperFunction: WrapperFunction, resultNames: Map<String, String>): String {
  val function = wrapperFunction.function
  val introduction = "The Vulkan function ${referenceLink(function.name)}."
  val comment = functionComments[function.name]?.let { "\n$it" }.orEmpty()

  val synchronizedObjects = function.synchronizedObjects.joinToString("\n") { "- ${synchronizedObjectText(it)}" }
  val synchronization =
    if (synchronizedObjects.isEmpty()) null else "Other threads must not use at the same time:\n$synchronizedObjects"

  // constants of extensions are not in the core, so they are left out
  val results = function.successCodes.mapNotNull { resultNames[it] }
  val errors = (function.errorCodes - generalErrors).mapNotNull { resultNames[it] }
  val tags = listOfNotNull(
    if (wrapperFunction.parameters.any { it.isVararg }) {
      "@param next The structs to query with the result, given by the names of their classes."
    } else {
      null
    },
    if (wrapperFunction.returnType == "VulkanResult") "@return ${links(results)}" else null,
    if (errors.isEmpty()) null else "@throws VulkanException with ${links(errors)}",
    sinceTag(function),
  )
  val paragraphs = listOfNotNull(introduction + comment, synchronization, tags.joinToString("\n"))
  val lines = paragraphs.joinToString("\n\n").lines()
  return (listOf("/**") + lines.map { " * $it".trimEnd() } + " */").joinToString("\n")
}

/** Returns the tag with all that is needed, as functions of an extension can need more than the extension. */
private fun sinceTag(function: VulkanFunction): String {
  val origin = function.origin
  val requirements = function.variants.map { it.requirements }
  if (origin is CoreVersion || requirements.any { it.size == 1 }) return origin.sinceTag
  return "@since " + requirements.joinToString(", or ") { it.joinToString(" with ", transform = ::requirementText) }
}

private fun requirementText(requirement: String): String =
  if (requirement.startsWith("VK_VERSION_")) {
    "Vulkan ${requirement.removePrefix("VK_VERSION_").replace('_', '.')}"
  } else {
    "`$requirement`"
  }

private fun links(resultNames: List<String>): String = resultNames.map { "[VulkanResult.$it]" }.let { links ->
  if (links.size == 1) links.single() else links.dropLast(1).joinToString() + " or " + links.last()
}

private fun synchronizedObjectText(synchronizedObject: String): String {
  val path = synchronizedObject.removePrefix("maybe:")
  val condition = if (path == synchronizedObject) "" else ", in some cases"
  if (' ' !in path) return "`${propertyName(path)}`$condition"

  val text = path.replace(extensionText, "").replace(markedName) { "`${it.groupValues[1]}`" }
  return escapedForKDoc(text)
}
