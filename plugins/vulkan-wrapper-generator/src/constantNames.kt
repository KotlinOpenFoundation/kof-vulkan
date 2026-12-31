package io.github.kotlinopenfoundation.vulkan.generator

private val wordStart = Regex("(?<=[a-z0-9])(?=[A-Z])")
private val upperCaseLetters = Regex("[A-Z]+")
private val flagsSuffix = Regex("Flags(\\d*)$")

/**
 * Returns the Kotlin names of the constants of [type] by their C names,
 * e.g. `TransferDstOptimal` for `VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL`.
 */
internal fun constantNames(type: VulkanEnumType): Map<String, String> {
  val namesByConstant = type.constants.associate { it.name to kotlinNameOf(it.name, type) }

  val clashes = namesByConstant.entries.groupBy({ it.value }, { it.key }).filterValues { it.size > 1 }
  check(clashes.isEmpty()) { "Constants of ${type.name} have the same Kotlin name: $clashes" }
  return namesByConstant
}

private fun kotlinNameOf(constantName: String, type: VulkanEnumType): String {
  val typeName = type.name.removeSuffix(extensionSuffixOf(type.name))
  val typeWords = typeName.replace(flagsSuffix, "").split(wordStart)
  // the constants of VkAccessFlags2 start with VK_ACCESS_2
  val typeNumber = flagsSuffix.find(typeName)?.groupValues?.get(1).orEmpty()
  val prefix = if (typeNumber.isEmpty()) typeWords else typeWords + typeNumber

  val suffix = extensionSuffixOf(constantName)
  val constantWords = constantName.removeSuffix("_$suffix").split('_')
  val prefixLength = constantWords.zip(prefix).takeWhile { (word, prefixWord) -> word.equals(prefixWord, true) }.size
  val words = constantWords.drop(prefixLength).let { if (type is VulkanFlags) it.withoutBitSuffix() else it }
  check(words.isNotEmpty()) { "The constant $constantName consists only of the name of its type ${type.name}" }

  // the type already says that its own constants belong to the extension
  val keptSuffix = if (suffix == "KHR" || type.name.endsWith(suffix)) "" else suffix
  val name = words.map(::capitalizeLetters).reduce(::joinWords) + keptSuffix
  return if (name.first().isDigit()) typeWords.last() + name else name
}

private fun List<String>.withoutBitSuffix(): List<String> = if (last() == "BIT") dropLast(1) else this

/** Capitalizes each group of letters (`R8G8`, `2Plane`); lower case letters of the C name are kept (`4x4`). */
private fun capitalizeLetters(word: String): String =
  upperCaseLetters.replace(word) { letters -> letters.value.lowercase().replaceFirstChar(Char::uppercase) }

/** Two numbers stay separate, as `R8_2Plane` would otherwise read like `R82`. */
private fun joinWords(start: String, next: String): String =
  if (start.last().isDigit() && next.first().isDigit()) "${start}_$next" else start + next
