package io.github.kotlinopenfoundation.vulkan.generator

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface VulkanWrapperGeneratorSettings {

  /** What the module contains: `core`, or the name of a group of extensions, e.g. `debug`. */
  val feature: String
}
