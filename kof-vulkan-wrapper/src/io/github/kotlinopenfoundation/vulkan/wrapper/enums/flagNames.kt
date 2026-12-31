package io.github.kotlinopenfoundation.vulkan.wrapper.enums

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi

private const val HEXADECIMAL = 16

/**
 * Returns the name of the flags [value], e.g. `Vertex + Fragment`.
 *
 * @param nameOf Returns the name of the constant with a value, which can also be a combination of flags,
 * or `null` if there is none.
 */
@VulkanModuleApi
fun flagNames(value: ULong, nameOf: (ULong) -> String?): String {
  val name = nameOf(value)
  if (name != null) return name
  if (value == 0uL) return "None"

  return (0 until ULong.SIZE_BITS)
    .map { position -> 1uL shl position }
    .filter { bit -> (value and bit) != 0uL }
    .joinToString(" + ") { bit -> nameOf(bit) ?: "0x${bit.toString(HEXADECIMAL)}" }
}
