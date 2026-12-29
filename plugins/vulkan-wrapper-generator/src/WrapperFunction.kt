package io.github.kotlinopenfoundation.vulkan.generator

/**
 * A function of the wrapper that is generated.
 *
 * @param returnType The Kotlin type of the result, or `null` if there is none.
 * @param body The statements of the function, the last one of which returns the result.
 */
internal data class WrapperFunction(
  val function: VulkanFunction,
  val parameters: List<FunctionParameter>,
  val returnType: String?,
  val body: List<String>,
)

/** @param defaultValue The Kotlin expression of the default value, or `null` if the parameter is required. */
internal data class FunctionParameter(
  val name: String,
  val type: String,
  val defaultValue: String? = null,
  val isVararg: Boolean = false,
)
