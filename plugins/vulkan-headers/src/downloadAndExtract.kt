package io.github.kotlinopenfoundation.vulkan.headers

import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream
import kotlin.io.path.createParentDirectories
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.outputStream

/**
 * Extracts the ZIP file at [uri] into [destination], dropping the top-level directory of the archive.
 * The ZIP file is kept as [archive] and downloaded only if it does not exist; existing extracted files are kept.
 */
internal fun downloadAndExtract(uri: URI, archive: Path, destination: Path) {
  if (!archive.isRegularFile()) {
    download(uri, archive)
  }
  unzipStrippingRoot(archive, destination)
}

private fun download(uri: URI, destination: Path) {
  println("Downloading $uri")
  val connection = uri.toURL().openConnection() as HttpURLConnection
  connection.instanceFollowRedirects = true
  connection.connect()
  if (connection.responseCode != HttpURLConnection.HTTP_OK) {
    error("Failed to download $uri: HTTP ${connection.responseCode}")
  }
  val partial = destination.resolveSibling("${destination.name}.part")
  partial.createParentDirectories()
  partial.outputStream().use { out -> connection.inputStream.use { it.copyTo(out) } }
  // e.g. the login page of a network, which would be kept for later builds
  check(isZipFile(partial)) { "The download of $uri is not a ZIP file, see $partial" }
  Files.move(partial, destination, StandardCopyOption.REPLACE_EXISTING)
}

private fun isZipFile(file: Path): Boolean = ZipInputStream(Files.newInputStream(file)).use { it.nextEntry != null }

/**
 * Extracts [archive] into [destination], dropping the archive's top-level directory.
 * Existing files are kept, so each entry is written to a temporary file first: an interrupted extraction
 * must not leave a truncated file that later builds would keep.
 */
private fun unzipStrippingRoot(archive: Path, destination: Path) {
  val root = destination.toAbsolutePath().normalize()
  ZipInputStream(Files.newInputStream(archive)).use { zip ->
    generateSequence { zip.nextEntry }.forEach { entry ->
      val relative = entry.name.substringAfter('/', "")
      if (relative.isEmpty() || entry.isDirectory) return@forEach
      val target = root.resolve(relative).normalize()
      require(target.startsWith(root)) { "Zip entry outside of destination: ${entry.name}" }
      if (target.exists()) return@forEach
      target.createParentDirectories()
      val partial = target.resolveSibling("${target.name}.part")
      Files.copy(zip, partial, StandardCopyOption.REPLACE_EXISTING)
      Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE)
    }
  }
}
