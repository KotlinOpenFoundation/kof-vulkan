package io.github.kotlinopenfoundation.vulkan.generator

/** Returns the Kotlin source file with the class for the pointers of all [functions] of the [owner]. */
internal fun functionTableSource(owner: VulkanFunctionOwner, functions: List<VulkanFunction>): String {
  val foreign = functions.filter { it.owner != owner }.map { it.name }
  require(foreign.isEmpty()) { "The functions $foreign do not belong to ${owner.tableName}" }

  val pointers = functions.joinToString("\n") {
    "  val ${it.name}: PFN_${it.name}? = source.find(\"${it.name}\")?.reinterpret()"
  }
  val description =
    if (owner.cType == null) "called without a handle" else "loaded for a ${referenceLink(owner.cType)}"

  return generatedFile(
    packageName = "$WRAPPER_PACKAGE.functions",
    imports = listOf("$WRAPPER_PACKAGE.VulkanModuleApi", "kotlinx.cinterop.reinterpret"),
    optIns = listOf("VulkanModuleApi"),
    declarations = """
      |/**
      | * The functions of the Vulkan core that are $description.
      | * They are `null` if they are not available, see [VulkanFunctionSource.notAvailable].
      | */
      |@VulkanModuleApi
      |class ${owner.tableName}(val source: VulkanFunctionSource) {
      |$pointers
      |}
      |
      |internal val ${owner.variantsProperty}: Map<String, List<VulkanFunctionVariant>> = mapOf(
      |${functions.joinToString("\n", transform = ::variantsEntry)}
      |)""".trimMargin(),
  )
}

/** The name of the property with the variants of the functions, e.g. `deviceFunctionVariants`. */
private val VulkanFunctionOwner.variantsProperty: String
  get() = tableName.removePrefix("Vulkan").removeSuffix("s").replaceFirstChar(Char::lowercase) + "Variants"

private fun variantsEntry(function: VulkanFunction): String {
  val variants = function.variants.joinToString("\n") { variant ->
    val arguments = (listOf(variant.name) + variant.requirements).joinToString { "\"$it\"" }
    "    VulkanFunctionVariant($arguments),"
  }
  return "  \"${function.name}\" to listOf(\n$variants\n  ),"
}
