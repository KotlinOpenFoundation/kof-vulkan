package io.github.kotlinopenfoundation.vulkan.generator

private val pointerPrefix = Regex("^p+(?=[A-Z])")

/** Maps the members of structs to Kotlin properties. Structs with chains are not supported yet. */
internal class StructMemberMapper(
  enumTypes: List<VulkanEnumType>,
  handles: List<VulkanHandle>,
  structs: List<VulkanStruct>,
) {

  private val enumTypesByName: Map<String, VulkanEnumType> =
    enumTypes.associateBy { it.name } +
      enumTypes.filterIsInstance<VulkanFlags>().filter { it.bitsName != null }.associateBy { it.bitsName.orEmpty() }

  private val handlesByName = handles.associateBy { it.name }
  private val structsByName = structs.associateBy { it.name }

  fun isSupported(struct: VulkanStruct): Boolean = struct.members.all { isSupported(it, struct) }

  private fun isSupported(member: VulkanMember, struct: VulkanStruct): Boolean {
    if (member.name == "pNext") return false

    val hasCount = struct.members.any { it.name == member.length }
    return when {
      member.isString -> struct.isReturnedOnly && member.arraySize != null
      member.isBytes -> hasCount
      member.arraySize != null -> isSupportedType(member.typeName)
      member.isPointer -> isSupportedType(member.typeName) && (hasCount || isOptionalStruct(member))
      else -> isSupportedType(member.typeName)
    }
  }

  private fun isOptionalStruct(member: VulkanMember): Boolean =
    member.isOptional && member.length == null && member.typeName in structsByName

  private fun isSupportedType(typeName: String): Boolean =
    typeName in numberMappings ||
      typeName == "VkBool32" ||
      typeName in enumTypesByName ||
      typeName in handWrittenUnions ||
      handlesByName[typeName]?.isDispatchable == false ||
      structsByName[typeName]?.let(::isSupported) == true

  /** Returns the properties for a [struct] that [isSupported]. The sizes of lists are not properties. */
  fun propertiesOf(struct: VulkanStruct): List<StructProperty> {
    require(isSupported(struct)) { "The members of ${struct.name} are not supported" }
    val listSizes = struct.members.mapNotNull { it.length }.toSet()

    return struct.members
      .filter { it.name !in listSizes || "${struct.name}.${it.name}" in explicitCounts }
      .map { propertyOf(it, struct) }
  }

  private fun propertyOf(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val key = "${struct.name}.${member.name}"
    val property = when {
      member.isString -> stringProperty(member)
      member.isBytes -> bytesProperty(member, struct)
      member.arraySize != null && member.length != null -> listOfArrayProperty(member, key)
      member.arraySize != null -> arrayProperty(member, member.arraySize, key)
      member.isPointer && member.length != null -> listProperty(member, struct)
      member.isPointer -> optionalStructProperty(member)
      else -> singleProperty(member, key)
    }
    val isRequired = struct.isReturnedOnly || key in requiredMembers
    return if (isRequired) property.copy(defaultValue = null) else property
  }

  private fun singleProperty(member: VulkanMember, key: String): StructProperty {
    val mapping = elementMapping(member, key)
    return StructProperty(
      name = member.name,
      type = mapping.kotlinType,
      defaultValue = defaultValue(member, key, mapping),
      writeStatements = listOf(mapping.writeStatement("native.${member.name}", member.name)),
      readExpression = mapping.fromNative?.invoke(member.name),
      comment = member.comment,
    )
  }

  private fun defaultValue(member: VulkanMember, key: String, mapping: ElementMapping): String? {
    val additionalDefault = additionalDefaults[key]
    val enumType = enumTypesByName[member.typeName]
    if (additionalDefault != null && enumType != null) {
      return "${enumType.wrapperName}.${constantNames(enumType).getValue(additionalDefault)}"
    }

    val isZeroDefault = member.isOptional || member.typeName == "VkBool32" || key in nullableHandles
    if (!isZeroDefault) return additionalDefault
    return checkNotNull(mapping.zero) { "The optional member $key needs a default value in the rules of the generator" }
  }

  /** Vulkan terminates the text with zero, but it is not read beyond the array otherwise. */
  private fun stringProperty(member: VulkanMember) = StructProperty(
    name = member.name,
    type = "String",
    defaultValue = null,
    writeStatements = emptyList(),
    readExpression = "${member.name}.readString(${member.arraySize}.toInt())",
    comment = member.comment,
  )

  private fun bytesProperty(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val name = propertyName(member)
    val count = countOf(member, struct)
    return StructProperty(
      name = name,
      type = "ByteArray",
      defaultValue = "ByteArray(0)".takeIf { count.isOptional },
      writeStatements = listOf(
        "native.${count.name} = $name.size.${conversionTo(count)}",
        "native.${member.name} = scratch.writeBytes($name)",
      ),
      readExpression = null,
      comment = member.comment,
    )
  }

  /** An array of which Vulkan fills only the first elements. */
  private fun listOfArrayProperty(member: VulkanMember, key: String): StructProperty {
    val mapping = elementMapping(member, key)
    val element = checkNotNull(mapping.fromNative) { "The elements of $key cannot be read" }("${member.name}[index]")
    return StructProperty(
      name = member.name,
      type = "List<${mapping.kotlinType}>",
      defaultValue = null,
      writeStatements = emptyList(),
      readExpression = "List(${member.length}.toInt()) { index -> $element }",
      comment = member.comment,
    )
  }

  private fun arrayProperty(member: VulkanMember, size: String, key: String): StructProperty {
    val name = member.name
    val uuidClass = uuidClasses[key]
    if (uuidClass != null) {
      return StructProperty(name, uuidClass, null, emptyList(), "$uuidClass($name.readUuid())", member.comment)
    }

    val className = checkNotNull(arrayClasses[key]) { "The array $key needs a class in the rules of the generator" }
    val mapping = elementMapping(member, key)
    val indices = 0 until size.toInt()
    return StructProperty(
      name = name,
      type = className,
      defaultValue = null,
      writeStatements = indices.map { mapping.writeStatement("native.$name[$it]", "$name.component${it + 1}()") },
      readExpression = mapping.fromNative?.let { read -> "$className(${indices.joinToString { read("$name[$it]") }})" },
      comment = member.comment,
    )
  }

  private fun listProperty(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val name = propertyName(member)
    val mapping = elementMapping(member, "${struct.name}.${member.name}")
    val element = mapping.writeStatement(if (mapping.isStruct) "variable" else "variable.value", "value")
    return StructProperty(
      name = name,
      type = "List<${mapping.kotlinType}>",
      defaultValue = "emptyList()".takeIf { member.isOptional || countOf(member, struct).isOptional },
      // the size is read only once, so that a list changed meanwhile cannot cause a write beyond the memory
      writeStatements = listOf("val ${name}Size = $name.size") + sizeStatement(member, struct) +
        "native.${member.name} = scratch.writeList($name, ${name}Size) { value, variable -> $element }",
      readExpression = null,
      comment = member.comment,
    )
  }

  /** Sets the count, or checks the size of the list if something else determines the count. */
  private fun sizeStatement(member: VulkanMember, struct: VulkanStruct): String {
    val name = propertyName(member)
    val size = "${name}Size"
    val count = countOf(member, struct)
    val firstList = struct.members.first { it.length == member.length }

    val (expectedSize, expectation) = when {
      "${struct.name}.${count.name}" in explicitCounts -> "${count.name}.toInt()" to "the ${count.name} \$${count.name}"
      member != firstList -> propertyName(firstList).let { "${it}Size" to "\$${it}Size $it" }
      else -> return "native.${count.name} = $size.${conversionTo(count)}"
    }
    val emptyAllowed = if (member.isOptional) "$size == 0 || " else ""
    return "require($emptyAllowed$size == $expectedSize) " +
      "{ \"${struct.wrapperName} has \$$size $name, but $expectation\" }"
  }

  private fun optionalStructProperty(member: VulkanMember): StructProperty {
    val name = propertyName(member)
    val structType = "${structsByName.getValue(member.typeName).wrapperName}?"
    return StructProperty(
      name = name,
      type = structType,
      defaultValue = "null",
      writeStatements = listOf(
        "native.${member.name} = $name?.let { value -> scratch.writeStruct { value.writeTo(it, scratch) } }",
      ),
      readExpression = null,
      comment = member.comment,
    )
  }

  private fun elementMapping(member: VulkanMember, key: String): ElementMapping {
    val typeName = member.typeName
    return when (typeName) {
      in numberMappings -> numberClasses[key]?.let { valueClassMapping(it) } ?: numberMappings.getValue(typeName)
      "VkBool32" -> booleanMapping
      in enumTypesByName -> enumMapping(enumTypesByName.getValue(typeName))
      in handlesByName -> handleMapping(member, key, handlesByName.getValue(typeName))
      in handWrittenUnions -> ElementMapping("Vulkan${typeName.removePrefix("Vk")}", isStruct = true, fromNative = null)
      else -> structMapping(structsByName.getValue(typeName))
    }
  }

  private fun enumMapping(type: VulkanEnumType): ElementMapping =
    valueClassMapping(type.wrapperName, zero = "${type.wrapperName}.None".takeIf { type is VulkanFlags })

  private fun handleMapping(member: VulkanMember, key: String, handle: VulkanHandle): ElementMapping {
    val className = handle.wrapperName
    val isList = member.length != null
    val isNullable = !isList && (member.isOptional || key in nullableHandles)
    check(isList || isNullable || !member.hasOwnRules) {
      "The rules of the generator do not say whether $key can be null"
    }
    if (isNullable) {
      return ElementMapping(
        kotlinType = "$className?",
        zero = "null",
        toNative = { "$it?.nativePointer" },
        fromNative = { "$it?.let(::$className)" },
      )
    }

    val nullMessage = "Vulkan returned no ${member.name} in ${key.substringBefore('.')}"
    return ElementMapping(
      kotlinType = className,
      toNative = { "$it.nativePointer" },
      fromNative = { "$className(checkNotNull($it) { \"$nullMessage\" })" },
    )
  }

  private fun structMapping(struct: VulkanStruct): ElementMapping {
    val isReadable = propertiesOf(struct).all { it.readExpression != null }
    return ElementMapping(
      kotlinType = struct.wrapperName,
      isStruct = true,
      fromNative = if (isReadable) ({ "$it.read()" }) else null,
    )
  }

  private fun countOf(member: VulkanMember, struct: VulkanStruct): VulkanMember =
    struct.members.single { it.name == member.length }

  private fun conversionTo(count: VulkanMember): String = "to${numberMappings.getValue(count.typeName).kotlinType}()"
}

/** Drops the prefix of pointers, e.g. `pBinds` or `ppEnabledLayerNames`. */
private fun propertyName(member: VulkanMember): String =
  member.name.replace(pointerPrefix, "").replaceFirstChar(Char::lowercase)

private val VulkanMember.isString: Boolean get() = typeName == "char"

private val VulkanMember.isBytes: Boolean get() = typeName == "void"
