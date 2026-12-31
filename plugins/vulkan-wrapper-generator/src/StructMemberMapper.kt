package io.github.kotlinopenfoundation.vulkan.generator

private val pointerPrefix = Regex("^p+(?=[A-Z])")

/** Maps the members of structs to Kotlin properties. */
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

  fun isSupported(struct: VulkanStruct): Boolean =
    struct.members.all { isSupported(it, struct) } && (!struct.isReturnedOnly || isReadable(struct))

  private fun isSupported(member: VulkanMember, struct: VulkanStruct): Boolean {
    val hasCount = hasCount(member, struct)
    return when {
      "${struct.name}.${member.name}" in resultMembers -> true
      member.isBytes && member.length == null -> true
      member.isWrittenByVulkan -> struct.isReturnedOnly && hasCount && isSupportedType(member.typeName)
      member.isString -> member.isPointer || (struct.isReturnedOnly && member.arraySize != null)
      member.isBytes -> hasCount
      member.arraySize != null ->
        isSupportedType(member.typeName) && (struct.isReturnedOnly || !isOnlyRead(member, struct))

      member.isPointer -> isSupportedType(member.typeName) && (hasCount || isPointerToSingleValue(member))
      else -> isSupportedType(member.typeName)
    }
  }

  private fun hasCount(member: VulkanMember, struct: VulkanStruct): Boolean =
    struct.members.any { it.name == member.length } || "${struct.name}.${member.name}" in computedListSizes

  /** Whether only the conversion to Kotlin is supported, as no struct for Vulkan has such an array in the core. */
  private fun isOnlyRead(member: VulkanMember, struct: VulkanStruct): Boolean {
    val key = "${struct.name}.${member.name}"
    return member.length != null || key in identifierClasses || key in arraysReadAsLists
  }

  private fun isPointerToSingleValue(member: VulkanMember): Boolean =
    member.length == null && (member.isOptional || member.typeName in structsByName)

  /**
   * Whether the struct can be converted to Kotlin.
   * Structs with a chain that Vulkan never fills are not converted.
   */
  fun isReadable(struct: VulkanStruct): Boolean =
    struct.chain?.isFilledByVulkan != false && propertiesOf(struct).all { it.readExpression != null }

  fun isSupportedType(typeName: String): Boolean =
    typeName in numberMappings ||
      typeName == "VkBool32" ||
      typeName in enumTypesByName ||
      typeName in handWrittenTypes ||
      typeName in handlesByName ||
      structsByName[typeName]?.let(::isSupported) == true

  /**
   * Returns the properties for a [struct] that [isSupported], except for its chain.
   * The sizes of lists and the members for results are not properties.
   */
  fun propertiesOf(struct: VulkanStruct): List<StructProperty> {
    require(struct.members.all { isSupported(it, struct) }) { "The members of ${struct.name} are not supported" }
    val listSizes = struct.members.mapNotNull { it.length }.toSet()

    return struct.members
      .filter { "${struct.name}.${it.name}" !in resultMembers }
      .filter { it.name !in listSizes || "${struct.name}.${it.name}" in explicitCounts }
      .map { propertyOf(it, struct) }
  }

  private fun propertyOf(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val key = "${struct.name}.${member.name}"
    val property = when {
      member.isString && member.arraySize != null -> returnedStringProperty(member)
      member.isBytes && member.length == null -> nativePointerProperty(member)
      member.isBytes -> bytesProperty(member, struct)
      member.isWrittenByVulkan -> filledListProperty(member, struct)
      member.arraySize != null && member.length != null -> listOfArrayProperty(member, member.length, key)
      member.arraySize != null && key in arraysReadAsLists -> listOfArrayProperty(member, member.arraySize, key)
      member.arraySize != null -> arrayProperty(member, member.arraySize, key)
      member.isPointer && hasCount(member, struct) -> listProperty(member, struct)
      member.isString -> stringProperty(member)
      member.isPointer -> pointerProperty(member, key)
      else -> singleProperty(member, key)
    }
    val isRequired = struct.isReturnedOnly || key in requiredMembers || key in explicitCounts
    return property.copy(
      defaultValue = if (isRequired) null else property.defaultValue,
      comment = listOfNotNull(replacedComments[key] ?: property.comment, additionalComments[key])
        .joinToString("; ").ifEmpty { null },
    )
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
    if (additionalDefault != null && enumType != null && additionalDefault.startsWith("VK_")) {
      return "${enumType.wrapperName}.${constantNames(enumType).getValue(additionalDefault)}"
    }

    val isZeroDefault = member.isOptional || member.typeName == "VkBool32" || key in nullableHandles
    if (additionalDefault != null || !isZeroDefault) return additionalDefault
    return checkNotNull(mapping.zero) { "The optional member $key needs a default value in the rules of the generator" }
  }

  /** Vulkan terminates the text with zero, but it is not read beyond the array otherwise. */
  private fun returnedStringProperty(member: VulkanMember) = StructProperty(
    name = member.name,
    type = "String",
    defaultValue = null,
    writeStatements = emptyList(),
    readExpression = "${member.name}.readString(${member.arraySize}.toInt())",
    comment = member.comment,
  )

  private fun stringProperty(member: VulkanMember): StructProperty {
    val name = propertyName(member)
    return StructProperty(
      name = name,
      type = if (member.isOptional) "String?" else "String",
      defaultValue = "null".takeIf { member.isOptional },
      writeStatements = listOf(
        if (member.isOptional) {
          "native.${member.name} = $name?.let { scratch.writeString(it) }"
        } else {
          "native.${member.name} = scratch.writeString($name)"
        },
      ),
      readExpression = null,
      comment = member.comment,
    )
  }

  private fun bytesProperty(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val name = propertyName(member)
    return StructProperty(
      name = name,
      type = "ByteArray",
      defaultValue = "ByteArray(0)".takeIf { countOf(member, struct).isOptional },
      writeStatements = listOf(
        "val ${name}Size = $name.size",
        sizeStatement(member, struct),
        "native.${member.name} = scratch.writeBytes($name)",
      ),
      readExpression = null,
      comment = member.comment,
    )
  }

  private fun nativePointerProperty(member: VulkanMember): StructProperty {
    val name = propertyName(member)
    return StructProperty(
      name = name,
      type = NATIVE_POINTER,
      defaultValue = null,
      writeStatements = listOf("native.${member.name} = $name"),
      readExpression = null,
      comment = "Has to be valid until the call returns, and large enough, which is not checked",
    )
  }

  /** A list whose size Vulkan returns in a first call, so that it can be filled in a second one. */
  private fun filledListProperty(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val mapping = elementMapping(member, "${struct.name}.${member.name}")
    return StructProperty(
      name = propertyName(member),
      type = "List<${mapping.kotlinType}>",
      defaultValue = null,
      writeStatements = emptyList(),
      readExpression = mapping.fromNative?.let { read ->
        "${member.name}.readList(${member.length}) { array, index -> ${read("array[index]")} }"
      },
      comment = member.comment,
      allocateStatement = "${member.name} = scratch.allocateList(${member.length})",
    )
  }

  /** An array of which Vulkan fills the first elements, whose number is [count]. */
  private fun listOfArrayProperty(member: VulkanMember, count: String, key: String): StructProperty {
    val mapping = elementMapping(member, key)
    val element = mapping.fromNative?.invoke("${member.name}[index]")
    return StructProperty(
      name = member.name,
      type = "List<${mapping.kotlinType}>",
      defaultValue = null,
      writeStatements = emptyList(),
      readExpression = element?.let { "List($count.toInt()) { index -> $it }" },
      comment = member.comment,
    )
  }

  private fun arrayProperty(member: VulkanMember, size: String, key: String): StructProperty {
    val name = member.name
    val identifierClass = identifierClasses[key]
    if (identifierClass != null) {
      val readFunction = if (size == "VK_LUID_SIZE") "readLuid" else "readUuid"
      val readExpression = "$identifierClass($name.$readFunction())"
      return StructProperty(name, identifierClass, null, emptyList(), readExpression, member.comment)
    }

    val className = checkNotNull(arrayClasses[key]) { "The array $key needs a class in the rules of the generator" }
    val mapping = elementMapping(member, key)
    val indices = 0 until size.toInt()
    return StructProperty(
      name = name,
      type = className,
      defaultValue = additionalDefaults[key],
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
      defaultValue = "emptyList()".takeIf {
        isEmptyAllowed(member, struct) || struct.members.any { it.name == member.length && it.isOptional }
      },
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
    val computedSize = computedListSizes["${struct.name}.${member.name}"]
    if (computedSize != null) return sizeCheck(member, struct, computedSize.first, computedSize.second)

    val count = countOf(member, struct)
    val firstList = struct.members.first { it.length == member.length }

    return when {
      "${struct.name}.${count.name}" in explicitCounts ->
        sizeCheck(member, struct, "${count.name}.toInt()", "the ${count.name} \$${count.name}")

      member != firstList -> propertyName(firstList).let { sizeCheck(member, struct, "${it}Size", "\$${it}Size $it") }
      else -> "native.${count.name} = $size.${conversionTo(count)}"
    }
  }

  private fun sizeCheck(member: VulkanMember, struct: VulkanStruct, expectedSize: String, expectation: String): String {
    val name = propertyName(member)
    val size = "${name}Size"
    val emptyCondition = emptyListConditions["${struct.name}.${member.name}"]
    val emptyAllowed = when {
      emptyCondition != null -> "($size == 0 && $emptyCondition) || "
      isEmptyAllowed(member, struct) -> "$size == 0 || "
      else -> ""
    }
    return "require($emptyAllowed$size == $expectedSize) " +
      "{ \"${struct.wrapperName} has \$$size $name, but $expectation\" }"
  }

  /** Whether a list can be empty although its count is not zero. */
  private fun isEmptyAllowed(member: VulkanMember, struct: VulkanStruct): Boolean =
    member.isOptional || "${struct.name}.${member.length}" in explicitCounts

  private fun pointerProperty(member: VulkanMember, key: String): StructProperty {
    val name = propertyName(member)
    val mapping = elementMapping(member, key)
    val write = mapping.writeStatement(if (mapping.isStruct) "variable" else "variable.value", "value")
    val value = if (member.isOptional) "$name?.let" else "$name.let"
    return StructProperty(
      name = name,
      type = if (member.isOptional) "${mapping.kotlinType}?" else mapping.kotlinType,
      defaultValue = "null".takeIf { member.isOptional },
      writeStatements = listOf(
        "native.${member.name} = $value { value -> scratch.writeVariable { variable -> $write } }",
      ),
      readExpression = null,
      comment = member.comment,
    )
  }

  /** Returns the mapping of a value or element of the [member], whose rules have the name [key]. */
  fun elementMapping(member: VulkanMember, key: String): ElementMapping {
    val typeName = member.typeName
    return when (typeName) {
      in numberMappings -> numberClasses[key]?.let { valueClassMapping(it) } ?: numberMappings.getValue(typeName)
      "VkBool32" -> booleanMapping
      "char" -> stringMapping
      in enumTypesByName -> enumMapping(enumTypesByName.getValue(typeName))
      in handlesByName -> handleMapping(member, key, handlesByName.getValue(typeName))
      in handWrittenTypes -> ElementMapping(wrapperNameOf(typeName), isStruct = true, fromNative = null)
      else -> structMapping(structsByName.getValue(typeName))
    }
  }

  private fun enumMapping(type: VulkanEnumType): ElementMapping =
    valueClassMapping(type.wrapperName, zero = "${type.wrapperName}.None".takeIf { type is VulkanFlags })

  private fun handleMapping(member: VulkanMember, key: String, handle: VulkanHandle): ElementMapping {
    val className = handle.wrapperName
    val isOptional = if (member.length != null) member.areElementsOptional else member.isOptional
    val isNullable = isOptional || key in nullableHandles
    check(isNullable || key in requiredHandles || !member.hasOwnRules) {
      "The rules of the generator do not say whether $key can be null"
    }
    if (isNullable) {
      return ElementMapping(
        kotlinType = "$className?",
        zero = "null",
        toNative = { "$it?.nativePointer" },
        fromNative = { value: String -> "$value?.let(::$className)" }.takeUnless { handle.isDispatchable },
      )
    }

    val nullMessage = "Vulkan returned no ${member.name} in ${key.substringBefore('.')}"
    return ElementMapping(
      kotlinType = className,
      toNative = { "$it.nativePointer" },
      // dispatchable handles need more than the pointer
      fromNative = { value: String -> "$className(checkNotNull($value) { \"$nullMessage\" })" }
        .takeUnless { handle.isDispatchable },
    )
  }

  private fun structMapping(struct: VulkanStruct) = ElementMapping(
    kotlinType = struct.wrapperName,
    isStruct = true,
    fromNative = if (isReadable(struct)) ({ "$it.read()" }) else null,
  )

  private fun countOf(member: VulkanMember, struct: VulkanStruct): VulkanMember =
    struct.members.single { it.name == member.length }

  private fun conversionTo(count: VulkanMember): String = "to${numberMappings.getValue(count.typeName).kotlinType}()"
}

/** Drops the prefix of pointers, e.g. `pBinds` or `ppEnabledLayerNames`. */
internal fun propertyName(member: VulkanMember): String = propertyName(member.name)

internal fun propertyName(memberName: String): String =
  memberName.replace(pointerPrefix, "").replaceFirstChar(Char::lowercase)

private val VulkanMember.isString: Boolean get() = typeName == "char"

private val VulkanMember.isBytes: Boolean get() = typeName == "void"
