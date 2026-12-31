@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.loader

import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.experimental.ExperimentalNativeApi
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VulkanLoaderTest {

  @Test
  fun `missing libraries are reported with their names`() {
    val failure = assertFailsWith<VulkanLoaderNotFoundException> {
      libraryFunction(listOf("no-such-library", "nor-this-one"), "vkGetInstanceProcAddr")
    }

    val message = failure.message.orEmpty()
    assertContains(message, "Cannot load no-such-library or nor-this-one")
    // Windows only has a number for the reason
    if (Platform.osFamily != OsFamily.WINDOWS) {
      assertContains(message.substringAfter(": "), Regex("no-such-library.*; .*nor-this-one"))
    }
  }

  @Test
  fun `the first library that can be loaded is used`() {
    val (libraryName, functionName) = when (Platform.osFamily) {
      OsFamily.WINDOWS -> "kernel32.dll" to "GetTickCount"
      OsFamily.MACOSX -> "/usr/lib/libSystem.B.dylib" to "getpid"
      else -> "libc.so.6" to "getpid"
    }

    assertEquals(
      libraryFunction(listOf(libraryName), functionName),
      libraryFunction(listOf("no-such-library", libraryName), functionName),
    )
  }
}
