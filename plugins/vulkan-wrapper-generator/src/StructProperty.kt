package io.github.kotlinopenfoundation.vulkan.generator

/** The type of data without a known size, which the wrapper cannot copy. */
internal const val NATIVE_POINTER = "COpaquePointer"

/**
 * A property of the Kotlin class for a struct.
 *
 * @param defaultValue The Kotlin expression of the default value, or `null` if the property is required.
 * @param writeStatements The statements that copy the property to the C struct `native`,
 * with memory from the `ScratchBuffer` `scratch`.
 * @param readExpression The expression that converts the member of the C struct in the receiver,
 * or `null` if it cannot be read.
 * @param allocateStatement The statement that allocates the memory for a list which Vulkan fills in a second call,
 * from the `ScratchBuffer` `scratch`, or `null` for other properties.
 */
internal data class StructProperty(
  val name: String,
  val type: String,
  val defaultValue: String?,
  val writeStatements: List<String>,
  val readExpression: String?,
  val comment: String?,
  val allocateStatement: String? = null,
) {

  /** Whether the property has to be compared by content. */
  val isArray: Boolean get() = type == "ByteArray"

  val isNativePointer: Boolean get() = type == NATIVE_POINTER
}
