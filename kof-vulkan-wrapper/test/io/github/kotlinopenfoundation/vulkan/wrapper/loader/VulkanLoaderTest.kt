@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class VulkanLoaderTest {

  @Test
  fun `a missing library is reported with its name`() {
    val failure = assertFailsWith<VulkanLoaderNotFoundException> {
      libraryFunction("no-such-vulkan-library", "vkGetInstanceProcAddr")
    }

    assertContains(failure.message.orEmpty(), "Cannot load no-such-vulkan-library")
  }
}
