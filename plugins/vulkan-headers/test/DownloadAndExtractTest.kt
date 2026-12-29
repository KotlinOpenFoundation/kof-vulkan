package io.github.kotlinopenfoundation.vulkan.headers

import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DownloadAndExtractTest {

  private val directory: Path = createTempDirectory("vulkan-download")
  private val archive = directory / "headers.zip"
  private val destination = directory / "headers"

  @OptIn(ExperimentalPathApi::class)
  @AfterTest
  fun deleteDirectory() = directory.deleteRecursively()

  @Test
  fun `an archive is extracted without its top-level directory`() {
    withServer(zipFile("Vulkan-Headers/registry/vk.xml", "registry")) { uri ->
      downloadAndExtract(uri, archive, destination)
    }

    assertEquals("registry", (destination / "registry" / "vk.xml").readText())
  }

  @Test
  fun `a download that is not a ZIP file is rejected and not kept as the archive`() {
    withServer("<html>Log in to this network</html>".encodeToByteArray()) { uri ->
      val failure = assertFailsWith<IllegalStateException> { downloadAndExtract(uri, archive, destination) }

      assertContains(failure.message.orEmpty(), "is not a ZIP file")
    }
    assertFalse(archive.exists())
  }

  private fun zipFile(name: String, content: String): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { zip ->
      zip.putNextEntry(ZipEntry(name))
      zip.write(content.encodeToByteArray())
    }
    return bytes.toByteArray()
  }

  private fun withServer(response: ByteArray, block: (URI) -> Unit) {
    val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    server.createContext("/") { exchange ->
      exchange.sendResponseHeaders(200, response.size.toLong())
      exchange.responseBody.use { it.write(response) }
    }
    server.start()
    try {
      block(URI("http://${server.address.address.hostAddress}:${server.address.port}/headers.zip"))
    } finally {
      server.stop(0)
    }
  }
}
