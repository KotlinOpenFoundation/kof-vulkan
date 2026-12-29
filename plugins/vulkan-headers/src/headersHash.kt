package io.github.kotlinopenfoundation.vulkan.headers

import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readBytes
import kotlin.io.path.relativeTo
import kotlin.io.path.walk

/**
 * Checks that the files used from [headers] have the [expectedHash], see [headersHash].
 *
 * The bindings and the wrapper are generated from these files, so a changed download would change the published code.
 */
internal fun verifyHeaders(headers: Path, expectedHash: String) {
  check((headers / "registry" / "vk.xml").exists() && (headers / "include").exists()) {
    "The Vulkan headers in $headers are not complete: delete this directory and its ZIP file to download them again"
  }

  val actualHash = headersHash(headers)
  check(actualHash == expectedHash) {
    "The Vulkan headers in $headers have the SHA-256 hash $actualHash, but $expectedHash is expected. " +
      "After a change of the version, review the new headers and update the hash. " +
      "Otherwise delete this directory and its ZIP file to download them again; if that does not help, do not use them."
  }
}

/**
 * Returns the SHA-256 hash of a list with the hash and path of `registry/vk.xml` and of each C header in [headers],
 * in the format of `sha256sum` and sorted by path.
 *
 * The downloaded archive is not hashed, as GitHub does not guarantee that generated archives stay identical.
 */
internal fun headersHash(headers: Path): String {
  val cHeaders = (headers / "include").walk().filter { it.extension == "h" }
  // plus would add the names in the path, as a Path is an Iterable
  val fileList = cHeaders.plusElement(headers / "registry" / "vk.xml")
    .associateBy { it.relativeTo(headers).invariantSeparatorsPathString }
    .toSortedMap()
    .map { (path, file) -> "${sha256(file.readBytes())}  $path\n" }
    .joinToString("")
  return sha256(fileList.encodeToByteArray())
}

private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
