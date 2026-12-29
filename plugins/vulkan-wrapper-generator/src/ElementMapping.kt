package io.github.kotlinopenfoundation.vulkan.generator

/**
 * The Kotlin type for a C type, and the conversion of a single value: a member, or an element of a list or array.
 *
 * @param zero The Kotlin expression for a value of zero, or `null` if there is none.
 * @param isStruct Whether the C value is copied in place and not assigned.
 * @param toNative Converts a Kotlin expression to the C value; not used for structs.
 * @param fromNative Converts an expression of the C value to Kotlin, or `null` if it cannot be read.
 */
internal class ElementMapping(
  val kotlinType: String,
  val zero: String? = null,
  val isStruct: Boolean = false,
  val toNative: (String) -> String = { it },
  val fromNative: ((String) -> String)?,
) {

  /** Returns the statement that copies the Kotlin expression [value] to the C variable [target]. */
  fun writeStatement(target: String, value: String): String =
    if (isStruct) "$value.writeTo($target, scratch)" else "$target = ${toNative(value)}"
}

internal fun valueClassMapping(className: String, zero: String? = null) = ElementMapping(
  kotlinType = className,
  zero = zero,
  toNative = { "$it.vulkanValue" },
  fromNative = { "$className($it)" },
)

internal val booleanMapping = ElementMapping(
  kotlinType = "Boolean",
  zero = "false",
  toNative = { "if ($it) 1u else 0u" },
  fromNative = { "$it != 0u" },
)

internal val numberMappings: Map<String, ElementMapping> = mapOf(
  "float" to numberMapping("Float", zero = "0f"),
  "int32_t" to numberMapping("Int", zero = "0"),
  "size_t" to numberMapping("ULong", zero = "0u"),
  "uint16_t" to numberMapping("UShort", zero = "0u"),
  "uint8_t" to numberMapping("UByte", zero = "0u"),
  "uint32_t" to numberMapping("UInt", zero = "0u"),
  "uint64_t" to numberMapping("ULong", zero = "0u"),
  "VkSampleMask" to numberMapping("UInt", zero = "0u"),
  "VkDeviceAddress" to numberMapping("ULong", zero = "0u"),
  "VkDeviceSize" to numberMapping("ULong", zero = "0u"),
)

/** Text that is passed to Vulkan. */
internal val stringMapping = ElementMapping(
  kotlinType = "String",
  toNative = { "scratch.writeString($it)" },
  fromNative = null,
)

private fun numberMapping(kotlinType: String, zero: String) = ElementMapping(kotlinType, zero, fromNative = { it })
