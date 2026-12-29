package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A property of the Kotlin class for a struct.
 *
 * @param defaultValue The Kotlin expression of the default value, or `null` if the property is required.
 * @param writeStatements The statements that copy the property to the C struct `native`,
 * with memory from the `ScratchBuffer` `scratch`.
 * @param readExpression The expression that converts the member of the C struct in the receiver,
 * or `null` if it cannot be read.
 */
internal data class StructProperty(
  val name: String,
  val type: String,
  val defaultValue: String?,
  val writeStatements: List<String>,
  val readExpression: String?,
  val comment: String?,
) {

  /** Whether the property has to be compared by content. */
  val isArray: Boolean get() = type == "ByteArray"
}
