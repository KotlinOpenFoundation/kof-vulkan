package io.github.kotlinopenfoundation.vulkan.generator

import org.w3c.dom.Element
import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.inputStream

private val cIdentifier = Regex("[A-Za-z_][A-Za-z0-9_]*")
private val vulkanVersion = Regex("\\d+\\.\\d+")
private val arraySize = Regex("\\[(\\w+)]")

/** Types that have no class in the wrapper: C code, and other names for numbers. */
private val ignoredCategories = setOf("include", "define", "basetype")

/** The Vulkan registry (`vk.xml`), without the parts that only concern Vulkan SC. */
internal class VulkanRegistry private constructor(root: Element) {

  private val features = root.children("feature")

  private val typesByName = root.children("types").flatMap { it.children("type") }
    .mapNotNull { type -> type.typeName()?.let { it to type } }
    .toMap()

  private val commandsByName = root.children("commands").flatMap { it.children("command") }
    .associateBy { it.functionName() }

  private val aliasNamesByCommand: Map<String, List<String>> =
    commandsByName.entries.filter { it.value.attribute("alias") != null }
      .groupBy({ it.value.requiredAttribute("alias") }, { it.key })

  private val extensions = root.children("extensions").flatMap { it.children("extension") }
    .filter { "vulkan" in it.attribute("supported").orEmpty().split(',') }

  private val extendedStructNames: Set<String> =
    typesByName.values.filter { it.attribute("alias") == null }.flatMap { it.extendedStructs() }.toSet()

  private val enumsByName: Map<String, Element> =
    root.children("enums").groupBy { it.requiredAttribute("name") }.mapValues { (name, elements) ->
      checkNotNull(elements.singleOrNull()) { "The Vulkan registry has ${elements.size} lists of constants for $name" }
    }

  private val addedConstantsByEnum: Map<String, List<VersionedElement>> =
    requiredByFeatures("enum")
      .filter { it.element.attribute("extends") != null }
      .groupBy { it.element.requiredAttribute("extends") }

  private val coreExtensionConstants: List<ExtensionConstant> =
    extensions.filter { it.attribute("name") in coreExtensions }.flatMap(::constantsOf)

  /** Fails if the [extension] has more than constants, which the core module would not contain. */
  private fun constantsOf(extension: Element): List<ExtensionConstant> {
    val name = identifier(extension.requiredAttribute("name"))
    return extension.children("require").flatMap { require ->
      val hasOnlyConstants = require.children("type").isEmpty() && require.children("command").isEmpty()
      check(hasOnlyConstants && require.attribute("depends") == null) {
        "The extension $name of the core module has types, functions or conditions"
      }
      require.children("enum").map { ExtensionConstant(it, name) }
    }
  }

  /** Returns the names of the constants that belong to no enum. */
  fun coreConstantNames(): Set<String> =
    (requiredByFeatures("enum").map { it.element } + coreExtensionConstants.map { it.element })
      .filter { it.attribute("extends") == null }
      .map { identifier(it.requiredAttribute("name")) }
      .toSet()

  /**
   * Returns the enums and flags of all versions of the Vulkan core, with the constants of the [coreExtensions].
   * Constants of other extensions are not included, as they belong to the module of the extension.
   */
  fun coreEnumTypes(): List<VulkanEnumType> =
    requiredByFeatures("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, version) -> enumTypeOf(identifier(type.requiredAttribute("name")), version) }

  /** Returns the handles of all versions of the Vulkan core. */
  fun coreHandles(): List<VulkanHandle> =
    requiredByFeatures("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, version) -> handleOf(identifier(type.requiredAttribute("name")), version) }

  /** Returns `null` for other kinds of types. */
  private fun handleOf(name: String, version: String): VulkanHandle? {
    val type = typesByName[name]?.takeIf { it.attribute("category") == "handle" } ?: return null

    val isDispatchable = when (val macro = type.children("type").singleOrNull()?.textContent) {
      "VK_DEFINE_HANDLE" -> true
      "VK_DEFINE_NON_DISPATCHABLE_HANDLE" -> false
      else -> error("The handle $name is defined with the unknown macro $macro")
    }
    return VulkanHandle(name, version, type.requiredAttribute("objtypeenum"), isDispatchable)
  }

  /** Returns the names of all types of the Vulkan core, also of those without a definition. */
  fun coreTypeNames(): Set<String> =
    requiredByFeatures("type").map { identifier(it.element.requiredAttribute("name")) }.toSet()

  /**
   * Returns the names of the types of the core that no other function returns, such as unions and function pointers.
   * Aliases of structs, C code and other names for numbers are not included, as nothing has to be generated for them.
   */
  fun otherCoreTypeNames(): Set<String> {
    val enumTypes = coreEnumTypes()
    val structNames = coreStructs().map { it.name }.toSet()
    val bitsNames = enumTypes.filterIsInstance<VulkanFlags>().mapNotNull { it.bitsName }
    val returnedNames = structNames + enumTypes.map { it.name } + bitsNames + coreHandles().map { it.name }

    return (coreTypeNames() - returnedNames).filterNot { name ->
      val type = typesByName[name]
      type?.attribute("category") in ignoredCategories || type?.attribute("alias") in structNames
    }.toSet()
  }

  /**
   * Returns the structs of all versions of the Vulkan core, without aliases.
   * Unions are not included.
   */
  fun coreStructs(): List<VulkanStruct> =
    requiredByFeatures("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, version) -> structOf(identifier(type.requiredAttribute("name")), version) }

  /** Returns `null` for other kinds of types. */
  private fun structOf(name: String, version: String): VulkanStruct? {
    val type = typesByName[name]?.takeIf { it.attribute("category") == "struct" } ?: return null
    if (type.attribute("alias") != null) return null

    val isReturnedOnly = type.attribute("returnedonly") == "true"
    val members = type.children("member")
    val chain = chainOf(name, type, members)
      ?: return VulkanStruct(name, version, isReturnedOnly, members.map(::memberOf))

    val ownMembers = members.drop(2).map(::memberOf)
    // not marked as returned, as applications have to provide the memory for the lists
    val isFilledByVulkan = chain.isFilledByVulkan && ownMembers.any { it.isWrittenByVulkan }
    return VulkanStruct(name, version, isReturnedOnly || isFilledByVulkan, ownMembers, chain)
  }

  /** Returns `null` if the struct has no chain, or no own `sType` like `VkBaseInStructure`. */
  private fun chainOf(name: String, type: Element, members: List<Element>): VulkanChain? {
    val structureType = members.firstOrNull()?.attribute("values") ?: return null
    val (typeMember, nextMember) = members.take(2).map(::memberOf)
    check(typeMember.name == "sType" && nextMember.name == "pNext") {
      "The struct $name does not start with the members sType and pNext"
    }
    return VulkanChain(
      structureType = identifier(structureType),
      isFilledByVulkan = nextMember.isWrittenByVulkan,
      isExtensible = name in extendedStructNames,
      extendedStructs = type.extendedStructs().map(::identifier),
    )
  }

  /** Returns the functions of all versions of the Vulkan core. */
  fun coreFunctions(): List<VulkanFunction> =
    requiredByFeatures("command")
      .distinctBy { it.element.requiredAttribute("name") }
      .map { (command, version) -> functionOf(identifier(command.requiredAttribute("name")), version) }

  private fun functionOf(name: String, version: String): VulkanFunction {
    val command = checkNotNull(commandsByName[name]) { "The Vulkan registry does not define the function $name" }
    val parameters = command.children("param")
    check(parameters.isNotEmpty()) { "The function $name has no parameters" }

    val coreVariant = VulkanFunctionVariant(name, setOf("VK_VERSION_${version.replace('.', '_')}"))
    val aliases = aliasNamesByCommand[name].orEmpty().map(::identifier)
    return VulkanFunction(
      name = name,
      sinceVersion = version,
      returnType = identifier(command.children("proto").single().children("type").single().textContent),
      parameters = parameters.map(::memberOf),
      variants = listOf(coreVariant) + aliases.flatMap(::extensionVariants),
      successCodes = command.resultCodes("successcodes"),
      errorCodes = command.resultCodes("errorcodes"),
      synchronizedObjects = parameters.mapNotNull(::synchronizedObject) +
        command.children("implicitexternsyncparams").flatMap { it.children("param") }.map { it.textContent },
    )
  }

  /** Returns a variant for each combination of extensions with the function [name]. */
  private fun extensionVariants(name: String): List<VulkanFunctionVariant> =
    extensions.flatMap { extension ->
      extension.children("require")
        .filter { require -> require.children("command").any { it.attribute("name") == name } }
        .flatMap { alternativesOf(it.attribute("depends")) }
        .map { VulkanFunctionVariant(name, setOf(identifier(extension.requiredAttribute("name"))) + it) }
    }.distinct()

  private fun requiredByFeatures(tagName: String): List<VersionedElement> =
    features.flatMap { feature ->
      val version = feature.requiredAttribute("number")
      // it is copied into the generated code, like names
      require(vulkanVersion.matches(version)) { "The Vulkan registry contains the version '$version'" }
      feature.children("require").flatMap { it.children(tagName) }.map { VersionedElement(it, version) }
    }

  /** Returns `null` for other kinds of types, and for `FlagBits` types, which are part of their flags. */
  private fun enumTypeOf(name: String, version: String): VulkanEnumType? {
    val type = typesByName[name] ?: return null

    return when (type.attribute("category")) {
      "enum" -> if (enumNamed(name).attribute("type") == "bitmask") null else enumOf(name, version)
      "bitmask" -> flagsOf(name, type, version)
      else -> null
    }
  }

  private fun enumOf(name: String, version: String): VulkanEnum {
    val elements = constantElements(name, version)
    check(elements.isNotEmpty()) { "The enum $name has no constants in the Vulkan core" }
    val constants = elements.map(::constantOf) + extensionConstantsOf(name, version)
    return VulkanEnum(name, version, constants, isSigned = elements.any { it.element.isNegative() })
  }

  private fun flagsOf(name: String, type: Element, version: String): VulkanFlags {
    val bitsName = type.attribute("requires") ?: type.attribute("bitvalues")
    val constants = bitsName?.let {
      constantElements(it, version).map(::constantOf) + extensionConstantsOf(it, version)
    }.orEmpty()

    val is64Bit = when (val valueType = type.children("type").singleOrNull()?.textContent) {
      "VkFlags" -> false
      "VkFlags64" -> true
      else -> error("The flags $name have the unknown value type $valueType")
    }
    return VulkanFlags(name, version, constants, is64Bit, bitsName)
  }

  private fun constantElements(enumName: String, enumVersion: String): List<VersionedElement> {
    val initialConstants = enumNamed(enumName).children("enum").map { VersionedElement(it, enumVersion) }
    return (initialConstants + addedConstantsByEnum[enumName].orEmpty())
      .filter { it.element.attribute("alias") == null }
      .distinctBy { it.element.requiredAttribute("name") }
  }

  private fun extensionConstantsOf(enumName: String, enumVersion: String): List<VulkanConstant> =
    coreExtensionConstants.filter { it.element.attribute("extends") == enumName }
      .map { constantOf(VersionedElement(it.element, enumVersion)).copy(extension = it.extension) }

  private fun enumNamed(name: String): Element =
    checkNotNull(enumsByName[name]) { "The Vulkan registry has no constants for the type $name" }

  companion object {

    fun read(file: Path): VulkanRegistry {
      val factory = DocumentBuilderFactory.newInstance().apply {
        // the registry is downloaded, so it must not be able to include other files
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
      }
      return VulkanRegistry(file.inputStream().use(factory.newDocumentBuilder()::parse).documentElement)
    }
  }
}

/** An [element] of the registry with the Vulkan [version] that introduced it. */
private data class VersionedElement(val element: Element, val version: String)

/** An [element] of the registry that defines a constant of the [extension]. */
private data class ExtensionConstant(val element: Element, val extension: String)

private fun constantOf(constant: VersionedElement) = VulkanConstant(
  name = identifier(constant.element.requiredAttribute("name")),
  sinceVersion = constant.version,
  comment = constant.element.attribute("comment"),
)

private fun memberOf(element: Element): VulkanMember {
  val comment = element.children("comment").singleOrNull()?.textContent
  val declaration = element.textContent.removeSuffix(comment.orEmpty())
  val isPointer = '*' in declaration
  val optionalLevels = element.attribute("optional")?.split(',').orEmpty()
  return VulkanMember(
    name = identifier(element.children("name").single().textContent),
    typeName = identifier(element.children("type").single().textContent),
    isPointer = isPointer,
    arraySize = arraySize.find(declaration)?.groupValues?.get(1),
    length = element.attribute("len")?.substringBefore(','),
    isWrittenByVulkan = isPointer && !declaration.trimStart().startsWith("const "),
    isOptional = optionalLevels.firstOrNull() == "true",
    areElementsOptional = optionalLevels.getOrNull(1) == "true",
    hasOwnRules = element.attribute("noautovalidity") == "true",
    comment = comment,
  )
}

private fun Element.resultCodes(attributeName: String): List<String> =
  attribute(attributeName)?.split(',').orEmpty().map(::identifier)

/** Returns `null` if several threads can use the parameter at the same time. */
private fun synchronizedObject(parameter: Element): String? {
  val name = parameter.children("name").single().textContent
  return when (val synchronization = parameter.attribute("externsync")) {
    "true" -> name
    "maybe" -> "maybe:$name"
    "false" -> null
    else -> synchronization
  }
}

/**
 * Returns the alternatives of a condition such as `VK_VERSION_1_1,VK_KHR_multiview`, in which a comma means "or",
 * and a plus sign "and".
 */
private fun alternativesOf(condition: String?): List<Set<String>> = when {
  condition == null -> listOf(emptySet())
  ',' in condition && '+' in condition -> error("The generator does not support the condition '$condition'")
  else -> condition.split(',').map { alternative -> alternative.split('+').map(::identifier).toSet() }
}

/** Names are copied into the generated code, so anything but an identifier could inject code. */
private fun identifier(name: String): String {
  require(cIdentifier.matches(name)) { "The Vulkan registry contains '$name', which is not a C identifier" }
  return name
}

/** Types defined with C code have their name in an element inside of it. */
private fun Element.typeName(): String? = attribute("name") ?: children("name").firstOrNull()?.textContent

private fun Element.functionName(): String =
  attribute("name") ?: children("proto").single().children("name").single().textContent

private fun Element.extendedStructs(): List<String> = attribute("structextends")?.split(',').orEmpty()

private fun Element.isNegative(): Boolean = attribute("dir") == "-" || attribute("value").orEmpty().startsWith("-")

/** The child elements with this [tagName] that apply to Vulkan. */
private fun Element.children(tagName: String): List<Element> =
  generateSequence(firstChild) { it.nextSibling }
    .filterIsInstance<Element>()
    .filter { it.tagName == tagName && it.isForVulkan() }
    .toList()

private fun Element.isForVulkan(): Boolean = attribute("api")?.split(',')?.contains("vulkan") ?: true

private fun Element.attribute(name: String): String? = getAttribute(name).ifEmpty { null }

private fun Element.requiredAttribute(name: String): String =
  checkNotNull(attribute(name)) { "An element <$tagName> of the Vulkan registry has no attribute '$name'" }
