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

/**
 * The Vulkan registry (`vk.xml`), limited to the types, constants and functions of some [features] of the wrapper.
 * It does not have the parts that only concern Vulkan SC.
 */
internal class VulkanRegistry private constructor(private val root: Element, private val features: Set<VulkanFeature>) {

  private val versions = root.children("feature")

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

  private val addedConstantsByEnum: Map<String, List<RequiredElement>> =
    requiredElements("enum")
      .filter { it.element.attribute("extends") != null }
      .groupBy { it.element.requiredAttribute("extends") }

  /** Returns the same registry for other [features]. */
  fun limitedTo(features: Set<VulkanFeature>): VulkanRegistry = VulkanRegistry(root, features)

  /** Returns the enums and flags, with the constants of all [features]. */
  fun enumTypes(): List<VulkanEnumType> =
    requiredElements("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, origin) -> enumTypeOf(identifier(type.requiredAttribute("name")), origin) }

  /** Returns the names of the constants that belong to no enum. */
  fun constantNames(): Set<String> =
    requiredElements("enum")
      .filter { it.element.attribute("extends") == null }
      .map { identifier(it.element.requiredAttribute("name")) }
      .toSet()

  fun handles(): List<VulkanHandle> =
    requiredElements("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, origin) -> handleOf(identifier(type.requiredAttribute("name")), origin) }

  /** Returns `null` for other kinds of types. */
  private fun handleOf(name: String, origin: VulkanOrigin): VulkanHandle? {
    val type = typesByName[name]?.takeIf { it.attribute("category") == "handle" } ?: return null

    val isDispatchable = when (val macro = type.children("type").singleOrNull()?.textContent) {
      "VK_DEFINE_HANDLE" -> true
      "VK_DEFINE_NON_DISPATCHABLE_HANDLE" -> false
      else -> error("The handle $name is defined with the unknown macro $macro")
    }
    return VulkanHandle(name, origin, type.requiredAttribute("objtypeenum"), isDispatchable)
  }

  /** Returns the names of all types, also of those without a definition. */
  fun typeNames(): Set<String> =
    requiredElements("type").map { identifier(it.element.requiredAttribute("name")) }.toSet()

  /**
   * Returns the names of the types that no other function returns, such as unions and function pointers.
   * Aliases of structs, C code and other names for numbers are not included, as nothing has to be generated for them.
   */
  fun otherTypeNames(): Set<String> {
    val enumTypes = enumTypes()
    val structNames = structs().map { it.name }.toSet()
    val bitsNames = enumTypes.filterIsInstance<VulkanFlags>().mapNotNull { it.bitsName }
    val returnedNames = structNames + enumTypes.map { it.name } + bitsNames + handles().map { it.name }

    return (typeNames() - returnedNames).filterNot { name ->
      val type = typesByName[name]
      type?.attribute("category") in ignoredCategories || type?.attribute("alias") in structNames
    }.toSet()
  }

  /**
   * Returns the structs, without aliases.
   * Unions are not included.
   */
  fun structs(): List<VulkanStruct> =
    requiredElements("type")
      .distinctBy { it.element.requiredAttribute("name") }
      .mapNotNull { (type, origin) -> structOf(identifier(type.requiredAttribute("name")), origin) }

  /** Returns `null` for other kinds of types. */
  private fun structOf(name: String, origin: VulkanOrigin): VulkanStruct? {
    val type = typesByName[name]?.takeIf { it.attribute("category") == "struct" } ?: return null
    if (type.attribute("alias") != null) return null

    val isReturnedOnly = type.attribute("returnedonly") == "true"
    val members = type.children("member")
    val chain = chainOf(name, type, members)
      ?: return VulkanStruct(name, origin, isReturnedOnly, members.map(::memberOf))

    val ownMembers = members.drop(2).map(::memberOf)
    // not marked as returned, as applications have to provide the memory for the lists
    val isFilledByVulkan = chain.isFilledByVulkan && ownMembers.any { it.isWrittenByVulkan }
    return VulkanStruct(name, origin, isReturnedOnly || isFilledByVulkan, ownMembers, chain)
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

  fun functions(): List<VulkanFunction> =
    requiredElements("command")
      .distinctBy { it.element.requiredAttribute("name") }
      .map { (command, origin) -> functionOf(identifier(command.requiredAttribute("name")), origin) }

  private fun functionOf(name: String, origin: VulkanOrigin): VulkanFunction {
    val command = checkNotNull(commandsByName[name]) { "The Vulkan registry does not define the function $name" }
    val parameters = command.children("param")
    check(parameters.isNotEmpty()) { "The function $name has no parameters" }

    val ownVariants = when (origin) {
      is CoreVersion -> listOf(VulkanFunctionVariant(name, setOf("VK_VERSION_${origin.version.replace('.', '_')}")))
      is VulkanExtension -> extensionVariants(name)
    }
    val aliases = aliasNamesByCommand[name].orEmpty().map(::identifier)
    return VulkanFunction(
      name = name,
      origin = origin,
      returnType = identifier(command.children("proto").single().children("type").single().textContent),
      parameters = parameters.map(::memberOf),
      variants = ownVariants + aliases.flatMap(::extensionVariants),
      successCodes = command.resultCodes("successcodes"),
      errorCodes = command.resultCodes("errorcodes"),
      synchronizedObjects = parameters.mapNotNull(::synchronizedObject) +
        command.children("implicitexternsyncparams").flatMap { it.children("param") }.map { it.textContent },
    )
  }

  /** Returns a variant for each combination of extensions with the function [name]. */
  private fun extensionVariants(name: String): List<VulkanFunctionVariant> =
    extensionRequirements("command", name).map { VulkanFunctionVariant(name, it) }

  /** Returns the alternatives of versions and extensions that are needed together for an element with the [name]. */
  private fun extensionRequirements(tagName: String, name: String): List<Set<String>> =
    extensions.flatMap { extension ->
      extension.children("require")
        .filter { require -> require.children(tagName).any { it.attribute("name") == name } }
        .flatMap { alternativesOf(it.attribute("depends")) }
        .map { setOf(identifier(extension.requiredAttribute("name"))) + it }
    }.distinct()

  /** Returns the elements of all [features]: those of the core by their versions, then those of extensions. */
  private fun requiredElements(tagName: String): List<RequiredElement> {
    val elementsOfCore = versions.filter { VulkanFeature.Core in features }.flatMap { version ->
      val number = version.requiredAttribute("number")
      // it is copied into the generated code, like names
      require(vulkanVersion.matches(number)) { "The Vulkan registry contains the version '$number'" }
      version.children("require").flatMap { it.children(tagName) }.map { RequiredElement(it, CoreVersion(number)) }
    }
    val extensionNames = features.flatMap { it.extensions }
    val elementsOfExtensions = extensions.filter { it.attribute("name") in extensionNames }.flatMap { extension ->
      val extensionName = identifier(extension.requiredAttribute("name"))
      extension.children("require").filter { isInWrapper(extension, it) }.flatMap { it.children(tagName) }.map {
        val requirements = extensionRequirements(tagName, it.requiredAttribute("name"))
        RequiredElement(it, VulkanExtension(extensionName, requirements))
      }
    }
    return elementsOfCore + elementsOfExtensions
  }

  /** Whether a part of the [extension] needs nothing except what the module of the extension can use. */
  private fun isInWrapper(extension: Element, require: Element): Boolean {
    val name = extension.requiredAttribute("name")
    val extensionNames =
      VulkanFeature.entries.filter { it == VulkanFeature.Core || name in it.extensions }.flatMap { it.extensions }
    return alternativesOf(require.attribute("depends")).any { requirements ->
      requirements.all { it.startsWith("VK_VERSION_") || it in extensionNames }
    }
  }

  /** Returns what the extensions of the [features] have only together with extensions of other modules. */
  fun omittedParts(): List<String> {
    val extensionNames = features.flatMap { it.extensions }
    return extensions.filter { it.attribute("name") in extensionNames }.flatMap { extension ->
      extension.children("require").filterNot { isInWrapper(extension, it) }.map { part ->
        val names = listOf("type", "enum", "command").flatMap(part::children).map { it.requiredAttribute("name") }
        "${extension.attribute("name")} with ${part.attribute("depends")}: ${names.joinToString()}"
      }
    }
  }

  /** Returns `null` for other kinds of types, and for `FlagBits` types, which are part of their flags. */
  private fun enumTypeOf(name: String, origin: VulkanOrigin): VulkanEnumType? {
    val type = typesByName[name] ?: return null

    return when (type.attribute("category")) {
      "enum" -> if (enumNamed(name).attribute("type") == "bitmask") null else enumOf(name, origin)
      "bitmask" -> flagsOf(name, type, origin)
      else -> null
    }
  }

  private fun enumOf(name: String, origin: VulkanOrigin): VulkanEnum {
    val elements = constantElements(name, origin)
    check(elements.isNotEmpty()) { "The enum $name has no constants in $features" }
    return VulkanEnum(name, origin, elements.map(::constantOf), isSigned = elements.any { it.element.isNegative() })
  }

  private fun flagsOf(name: String, type: Element, origin: VulkanOrigin): VulkanFlags {
    val bitsName = type.attribute("requires") ?: type.attribute("bitvalues")
    val constants = bitsName?.let { constantElements(it, origin).map(::constantOf) }.orEmpty()

    val is64Bit = when (val valueType = type.children("type").singleOrNull()?.textContent) {
      "VkFlags" -> false
      "VkFlags64" -> true
      else -> error("The flags $name have the unknown value type $valueType")
    }
    return VulkanFlags(name, origin, constants, is64Bit, bitsName)
  }

  private fun constantElements(enumName: String, enumOrigin: VulkanOrigin): List<RequiredElement> {
    val initialConstants = enumNamed(enumName).children("enum").map { RequiredElement(it, enumOrigin) }
    return (initialConstants + addedConstantsByEnum[enumName].orEmpty())
      .filter { it.element.attribute("alias") == null }
      .distinctBy { it.element.requiredAttribute("name") }
  }

  private fun enumNamed(name: String): Element =
    checkNotNull(enumsByName[name]) { "The Vulkan registry has no constants for the type $name" }

  companion object {

    fun read(file: Path, features: Set<VulkanFeature> = setOf(VulkanFeature.Core)): VulkanRegistry {
      val factory = DocumentBuilderFactory.newInstance().apply {
        // the registry is downloaded, so it must not be able to include other files
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
      }
      return VulkanRegistry(file.inputStream().use(factory.newDocumentBuilder()::parse).documentElement, features)
    }
  }
}

/** An [element] of the registry with the version or extension that contains it. */
private data class RequiredElement(val element: Element, val origin: VulkanOrigin)

private fun constantOf(constant: RequiredElement) = VulkanConstant(
  name = identifier(constant.element.requiredAttribute("name")),
  origin = constant.origin,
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
