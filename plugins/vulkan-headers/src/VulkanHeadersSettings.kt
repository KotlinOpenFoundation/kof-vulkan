package io.github.kotlinopenfoundation.vulkan.headers

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface VulkanHeadersSettings {

  /**
   * Version of the Vulkan SDK whose headers are downloaded, e.g. `1.4.370.0`.
   */
  val version: String get() = "1.4.370.0"

  /**
   * Kotlin package of the generated Vulkan bindings.
   */
  val packageName: String get() = "io.github.kotlinopenfoundation.vulkan.cinterop"
}
