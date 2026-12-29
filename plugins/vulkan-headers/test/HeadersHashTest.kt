package io.github.kotlinopenfoundation.vulkan.headers

import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createParentDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteExisting
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** Calculated with `sha256sum include/vulkan/vulkan.h include/vulkan/vulkan_core.h registry/vk.xml | sha256sum`. */
private const val EXPECTED_HASH = "621188528738f489d7e6e09c60680f6362233808e8fb5aa4bfd86741e95babb9"

class HeadersHashTest {

  private val headers: Path = createTempDirectory("vulkan-headers").also {
    write(it / "include" / "vulkan" / "vulkan_core.h", "core")
    write(it / "include" / "vulkan" / "vulkan.h", "main")
    write(it / "registry" / "vk.xml", "registry")
  }

  @OptIn(ExperimentalPathApi::class)
  @AfterTest
  fun deleteHeaders() = headers.deleteRecursively()

  @Test
  fun `the hash is the same as that of sha256sum`() {
    assertEquals(EXPECTED_HASH, headersHash(headers))
  }

  @Test
  fun `the hash changes with the registry`() {
    write(headers / "registry" / "vk.xml", "changed")

    assertNotEquals(EXPECTED_HASH, headersHash(headers))
  }

  @Test
  fun `the hash changes with an additional header`() {
    write(headers / "include" / "vk_video" / "added.h", "")

    assertNotEquals(EXPECTED_HASH, headersHash(headers))
  }

  @Test
  fun `files that are not used do not change the hash`() {
    write(headers / "include" / "vulkan" / "vulkan.hpp", "C++")
    write(headers / "README.md", "documentation")

    assertEquals(EXPECTED_HASH, headersHash(headers))
  }

  @Test
  fun `headers with the expected hash are accepted`() {
    verifyHeaders(headers, EXPECTED_HASH)
  }

  @Test
  fun `changed headers are rejected with both hashes`() {
    write(headers / "include" / "vulkan" / "vulkan.h", "changed")

    val failure = assertFailsWith<IllegalStateException> { verifyHeaders(headers, EXPECTED_HASH) }

    assertContains(failure.message.orEmpty(), EXPECTED_HASH)
    assertContains(failure.message.orEmpty(), headersHash(headers))
  }

  @Test
  fun `incomplete headers are rejected with the advice to download them again`() {
    (headers / "registry" / "vk.xml").deleteExisting()

    val failure = assertFailsWith<IllegalStateException> { verifyHeaders(headers, EXPECTED_HASH) }

    assertContains(failure.message.orEmpty(), "delete this directory and its ZIP file")
  }

  private fun write(file: Path, content: String) {
    file.createParentDirectories()
    file.writeText(content)
  }
}
