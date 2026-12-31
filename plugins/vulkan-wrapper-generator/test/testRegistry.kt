package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.io.path.createTempFile
import kotlin.io.path.deleteExisting
import kotlin.io.path.writeText

internal val VERSION_1_0 = CoreVersion("1.0")

/** Returns the registry with the [content] of its root element. */
internal fun registry(content: String): VulkanRegistry = readRegistry("<registry>$content</registry>")

/** Returns a registry whose core has all the [types], given as pairs of a name and its definition. */
internal fun registryWithTypes(vararg types: Pair<String, String>, enums: String = ""): VulkanRegistry = registry(
  """
  <types>${types.joinToString("") { (_, definition) -> definition }}</types>
  $enums
  <feature api="vulkan" name="VK_VERSION_1_0" number="1.0">
    <require>${types.joinToString("") { (name, _) -> """<type name="$name"/>""" }}</require>
  </feature>
  """,
)

internal fun readRegistry(xml: String): VulkanRegistry {
  val file = createTempFile("vk", ".xml")
  try {
    file.writeText(xml)
    return VulkanRegistry.read(file)
  } finally {
    file.deleteExisting()
  }
}
