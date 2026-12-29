package io.github.kotlinopenfoundation.vulkan.generator

import org.w3c.dom.Element
import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.inputStream

private val cIdentifier = Regex("[A-Za-z_][A-Za-z0-9_]*")
private val arraySize = Regex("\\[(\\w+)]")

/** The Vulkan registry (`vk.xml`), without the parts that only concern Vulkan SC. */
internal class VulkanRegistry private constructor(root: Element) {

  private val features = root.children("feature")

  private val typesByName = root.children("types").flatMap { it.children("type") }
    .mapNotNull { type -> type.typeName()?.let { it to type } }
    .toMap()

  private val extendedStructNames: Set<String> =
    typesByName.values.filter { it.attribute("alias") == null }.flatMap { it.extendedStructs() }.toSet()

  private val enumsByName = root.children("enums").associateBy { it.requiredAttribute("name") }

  private val addedConstantsByEnum: Map<String, List<VersionedElement>> =
    requiredByFeatures("enum")
      .filter { it.element.attribute("extends") != null }
      .groupBy { it.element.requiredAttribute("extends") }

  /**
   * Returns the enums and flags of all versions of the Vulkan core.
   * Constants of extensions are not included, as they belong to the module of the extension.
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

  /** Returns the structs of all versions of the Vulkan core, without aliases. Unions are not included. */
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
    return VulkanStruct(name, version, isReturnedOnly, members.drop(2).map(::memberOf), chain)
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

  private fun requiredByFeatures(tagName: String): List<VersionedElement> =
    features.flatMap { feature ->
      val version = feature.requiredAttribute("number")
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
    return VulkanEnum(name, version, elements.map(::constantOf), isSigned = elements.any { it.element.isNegative() })
  }

  private fun flagsOf(name: String, type: Element, version: String): VulkanFlags {
    val bitsName = type.attribute("requires") ?: type.attribute("bitvalues")
    val constants = bitsName?.let { constantElements(it, version).map(::constantOf) }.orEmpty()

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

private fun constantOf(constant: VersionedElement) = VulkanConstant(
  name = identifier(constant.element.requiredAttribute("name")),
  sinceVersion = constant.version,
  comment = constant.element.attribute("comment"),
)

private fun memberOf(element: Element): VulkanMember {
  val comment = element.children("comment").singleOrNull()?.textContent
  val declaration = element.textContent.removeSuffix(comment.orEmpty())
  val isPointer = '*' in declaration
  return VulkanMember(
    name = identifier(element.children("name").single().textContent),
    typeName = identifier(element.children("type").single().textContent),
    isPointer = isPointer,
    arraySize = arraySize.find(declaration)?.groupValues?.get(1),
    length = element.attribute("len")?.substringBefore(','),
    isWrittenByVulkan = isPointer && !declaration.trimStart().startsWith("const "),
    isOptional = element.attribute("optional")?.substringBefore(',') == "true",
    hasOwnRules = element.attribute("noautovalidity") == "true",
    comment = comment,
  )
}

/** Names are copied into the generated code, so anything but an identifier could inject code. */
private fun identifier(name: String): String {
  require(cIdentifier.matches(name)) { "The Vulkan registry contains '$name', which is not a C identifier" }
  return name
}

/** Types defined with C code have their name in an element inside of it. */
private fun Element.typeName(): String? = attribute("name") ?: children("name").firstOrNull()?.textContent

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
