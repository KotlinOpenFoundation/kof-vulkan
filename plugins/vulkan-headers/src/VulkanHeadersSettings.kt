package io.github.kotlinopenfoundation.vulkan.headers

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface VulkanHeadersSettings {

  /**
   * Version of the Vulkan SDK whose headers are downloaded, e.g. `1.4.370.0`.
   */
  val version: String

  /**
   * SHA-256 hash of the registry and headers of this version; the build fails if the downloaded files have another one.
   */
  val sha256: String

  /**
   * Kotlin package of the generated Vulkan bindings.
   */
  val packageName: String get() = "io.github.kotlinopenfoundation.vulkan.cinterop"
}
