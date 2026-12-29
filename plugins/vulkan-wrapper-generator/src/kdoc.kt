package io.github.kotlinopenfoundation.vulkan.generator

private const val REFERENCE_URL = "https://registry.khronos.org/vulkan/specs/latest/man/html"

/** A reference to a chapter of the specification, e.g. `See <<devsandqueues-lost-device>>`. */
private val chapterReference = Regex("\\s*See <<[^>]*>>")

/** Returns a KDoc link to the reference page of the C type [typeName]. */
internal fun referenceLink(typeName: String): String = "[$typeName]($REFERENCE_URL/$typeName.html)"

/** Prevents that a comment of the registry ends the KDoc comment, starts a nested one or contains links. */
internal fun escapedForKDoc(comment: String): String =
  comment.replace(chapterReference, "")
    .replace(Regex("\\s+"), " ")
    .trim()
    .replace("*/", "*&#47;")
    .replace("/*", "&#47;*")
    .replace("[", "\\[")
    .replace("]", "\\]")
