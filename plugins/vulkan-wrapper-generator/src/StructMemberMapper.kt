package io.github.kotlinopenfoundation.vulkan.generator

private val numberTypes = mapOf(
  "float" to NumberType("Float", zero = "0f"),
  "int32_t" to NumberType("Int", zero = "0"),
  "size_t" to NumberType("ULong", zero = "0u"),
  "uint8_t" to NumberType("UByte", zero = "0u"),
  "uint32_t" to NumberType("UInt", zero = "0u"),
  "uint64_t" to NumberType("ULong", zero = "0u"),
  "VkDeviceSize" to NumberType("ULong", zero = "0u"),
)

private class NumberType(val kotlinType: String, val zero: String)

/**
 * A property of the Kotlin class for a struct.
 *
 * @param defaultValue The Kotlin expression of the default value, or `null` if the property is required.
 * @param writeStatement The statement that copies the property to the C struct `native`.
 * @param readExpression The expression that converts the member of the C struct in the receiver.
 */
internal data class StructProperty(
  val name: String,
  val type: String,
  val defaultValue: String?,
  val writeStatement: String,
  val readExpression: String,
  val comment: String?,
)

/**
 * Maps the members of structs to Kotlin properties.
 *
 * Structs with pointers, arrays, unions or dispatchable handles are not supported yet.
 */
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
    struct.members.all { member -> !member.isPointer && !member.isArray && isSupportedType(member.typeName) }

  private fun isSupportedType(typeName: String): Boolean =
    typeName in numberTypes ||
      typeName == "VkBool32" ||
      typeName in enumTypesByName ||
      handlesByName[typeName]?.isDispatchable == false ||
      structsByName[typeName]?.let(::isSupported) == true

  /** Returns the properties for a [struct] that [isSupported]. */
  fun propertiesOf(struct: VulkanStruct): List<StructProperty> {
    require(isSupported(struct)) { "The members of ${struct.name} are not supported" }
    return struct.members.map { propertyOf(it, struct) }
  }

  private fun propertyOf(member: VulkanMember, struct: VulkanStruct): StructProperty {
    val key = "${struct.name}.${member.name}"
    val property = when (val typeName = member.typeName) {
      in numberTypes -> numberProperty(member, key, numberTypes.getValue(typeName))
      "VkBool32" -> booleanProperty(member)
      in enumTypesByName -> enumProperty(member, key, enumTypesByName.getValue(typeName))
      in handlesByName -> handleProperty(member, key, handlesByName.getValue(typeName))
      else -> structProperty(member, structsByName.getValue(typeName))
    }
    val isRequired = struct.isReturnedOnly || key in requiredMembers
    return if (isRequired) property.copy(defaultValue = null) else property
  }

  private fun numberProperty(member: VulkanMember, key: String, numberType: NumberType): StructProperty {
    val indexClass = indexClasses[key]
    if (indexClass != null) return valueClassProperty(member, indexClass, defaultValue = null)

    return StructProperty(
      name = member.name,
      type = numberType.kotlinType,
      defaultValue = additionalDefaults[key] ?: numberType.zero.takeIf { member.isOptional },
      writeStatement = "native.${member.name} = ${member.name}",
      readExpression = member.name,
      comment = member.comment,
    )
  }

  private fun booleanProperty(member: VulkanMember) = StructProperty(
    name = member.name,
    type = "Boolean",
    defaultValue = "false",
    writeStatement = "native.${member.name} = if (${member.name}) 1u else 0u",
    readExpression = "${member.name} != 0u",
    comment = member.comment,
  )

  private fun enumProperty(member: VulkanMember, key: String, type: VulkanEnumType): StructProperty {
    val additionalDefault = additionalDefaults[key]?.let { constantNames(type).getValue(it) }
    val defaultConstant = additionalDefault ?: if (member.isOptional) optionalConstant(key, type) else null
    return valueClassProperty(member, type.wrapperName, defaultConstant?.let { "${type.wrapperName}.$it" })
  }

  private fun optionalConstant(key: String, type: VulkanEnumType): String {
    check(type is VulkanFlags) { "The optional enum $key needs a default value in the rules of the generator" }
    return "None"
  }

  private fun valueClassProperty(member: VulkanMember, className: String, defaultValue: String?) = StructProperty(
    name = member.name,
    type = className,
    defaultValue = defaultValue,
    writeStatement = "native.${member.name} = ${member.name}.vulkanValue",
    readExpression = "$className(${member.name})",
    comment = member.comment,
  )

  private fun handleProperty(member: VulkanMember, key: String, handle: VulkanHandle): StructProperty {
    val className = handle.wrapperName
    val isNullable = member.isOptional || key in nullableHandles
    check(isNullable || !member.hasOwnRules) { "The rules of the generator do not say whether $key can be null" }

    val value = if (isNullable) "${member.name}?" else member.name
    val nullMessage = "Vulkan returned no ${member.name} in ${key.substringBefore('.')}"
    val nonNullValue = "checkNotNull(${member.name}) { \"$nullMessage\" }"
    return StructProperty(
      name = member.name,
      type = if (isNullable) "$className?" else className,
      defaultValue = if (isNullable) "null" else null,
      writeStatement = "native.${member.name} = $value.nativePointer",
      readExpression = if (isNullable) "$value.let(::$className)" else "$className($nonNullValue)",
      comment = member.comment,
    )
  }

  private fun structProperty(member: VulkanMember, struct: VulkanStruct) = StructProperty(
    name = member.name,
    type = struct.wrapperName,
    defaultValue = null,
    writeStatement = "${member.name}.writeTo(native.${member.name})",
    readExpression = "${member.name}.read()",
    comment = member.comment,
  )
}
