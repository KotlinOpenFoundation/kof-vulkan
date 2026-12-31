@file:OptIn(
  ExperimentalForeignApi::class,
  ExperimentalNativeApi::class,
  NativeRuntimeApi::class,
  ObsoleteWorkersApi::class,
  VulkanModuleApi::class,
  VulkanNativeInterop::class,
)

package io.github.kotlinopenfoundation.vulkan.wrapper.functions

import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateDebugUtilsMessengerEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkCreateInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkDestroyDebugUtilsMessengerEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkDestroyInstance
import io.github.kotlinopenfoundation.vulkan.cinterop.PFN_vkGetInstanceProcAddr
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_ERROR_OUT_OF_HOST_MEMORY
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_FALSE
import io.github.kotlinopenfoundation.vulkan.cinterop.VK_SUCCESS
import io.github.kotlinopenfoundation.vulkan.cinterop.VkBool32
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.cinterop.VkDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.FakeVulkan
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanException
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import io.github.kotlinopenfoundation.vulkan.wrapper.constants.VK_EXT_DEBUG_UTILS_EXTENSION_NAME
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageSeverityFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.enums.VulkanDebugUtilsMessageTypeFlagsEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanDebugUtilsMessengerEXTHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.VulkanInstanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.handles.instanceHandle
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.VulkanLoader
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.withScratchBuffer
import io.github.kotlinopenfoundation.vulkan.wrapper.memory.writeVariable
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCallbackDataEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCallbackEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanDebugUtilsMessengerCreateInfoEXT
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.VulkanInstanceCreateInfo
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.writeTo
import io.github.oshai.kotlinlogging.Appender
import io.github.oshai.kotlinlogging.DirectLoggerFactory
import io.github.oshai.kotlinlogging.KLoggingEvent
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.free
import kotlinx.cinterop.invoke
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.native.ref.WeakReference
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private var creationResult = VK_SUCCESS
private var destroyedNothing = false

/** Like real drivers, the fake one copies the struct; the address of the copy is the handle. */
private fun copied(createInfo: COpaquePointer?): CPointer<VkDebugUtilsMessengerCreateInfoEXT> {
  val source = checkNotNull(createInfo).reinterpret<VkDebugUtilsMessengerCreateInfoEXT>().pointed
  val copy = nativeHeap.alloc<VkDebugUtilsMessengerCreateInfoEXT>()
  copy.pfnUserCallback = source.pfnUserCallback
  copy.pUserData = source.pUserData
  return copy.ptr
}

/** Calls the callback of a messenger or an instance and returns its result. */
private fun send(handle: COpaquePointer, message: String): VkBool32 = withScratchBuffer { scratch ->
  val createInfo = handle.reinterpret<VkDebugUtilsMessengerCreateInfoEXT>().pointed
  val callbackData = VulkanDebugUtilsMessengerCallbackDataEXT(messageIdNumber = 1, message = message)
  val callback = checkNotNull(createInfo.pfnUserCallback)
  callback(
    VulkanDebugUtilsMessageSeverityFlagsEXT.Error.vulkanValue,
    VulkanDebugUtilsMessageTypeFlagsEXT.Validation.vulkanValue,
    scratch.writeVariable<VkDebugUtilsMessengerCallbackDataEXT> { callbackData.writeTo(it, scratch) },
    createInfo.pUserData,
  )
}

private val createMessenger: PFN_vkCreateDebugUtilsMessengerEXT = staticCFunction { _, createInfo, _, messenger ->
  if (creationResult == VK_SUCCESS) checkNotNull(messenger).pointed.value = copied(createInfo).reinterpret()
  creationResult
}

private val destroyMessenger: PFN_vkDestroyDebugUtilsMessengerEXT = staticCFunction { _, messenger, _ ->
  if (messenger == null) destroyedNothing = true else nativeHeap.free(messenger.rawValue)
}

private val createInstance: PFN_vkCreateInstance = staticCFunction { createInfo, _, instance ->
  val copy = copied(checkNotNull(createInfo).pointed.pNext)
  val _ = send(copy, "create")
  if (creationResult == VK_SUCCESS) {
    checkNotNull(instance).pointed.value = copy.reinterpret()
  } else {
    nativeHeap.free(copy)
  }
  creationResult
}

private val destroyInstance: PFN_vkDestroyInstance = staticCFunction { instance, _ ->
  val _ = send(checkNotNull(instance), "destroy")
  nativeHeap.free(instance.rawValue)
}

/** Collects the messages, as an object so that a test can find out whether it is still in memory. */
private class ReceivedMessages {

  val texts = mutableListOf<String?>()
}

private class CollectingAppender : Appender {

  val events = mutableListOf<KLoggingEvent>()

  override fun log(loggingEvent: KLoggingEvent) {
    events += loggingEvent
  }
}

class MessengersTest {

  private val instance = instanceHandle(80, enabledExtensions = listOf(VK_EXT_DEBUG_UTILS_EXTENSION_NAME))
  private val defaultLoggerFactory = KotlinLoggingConfiguration.loggerFactory
  private val defaultAppender = KotlinLoggingConfiguration.direct.appender

  @BeforeTest
  fun resetDriver() {
    creationResult = VK_SUCCESS
    destroyedNothing = false
    FakeVulkan.reset()
    FakeVulkan.callableFunctions = mapOf(
      "vkCreateDebugUtilsMessengerEXT" to createMessenger,
      "vkDestroyDebugUtilsMessengerEXT" to destroyMessenger,
      "vkCreateInstance" to createInstance,
      "vkDestroyInstance" to destroyInstance,
    )
  }

  @BeforeTest
  fun useAppenders() {
    // the default on macOS is the log of the system, which ignores the appenders
    KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory
  }

  @AfterTest
  fun resetLogging() {
    KotlinLoggingConfiguration.direct.appender = defaultAppender
    KotlinLoggingConfiguration.loggerFactory = defaultLoggerFactory
  }

  @Test
  fun `a messenger passes messages to its callback`() {
    val calls = mutableListOf<List<Any>>()
    val messenger = vkCreateDebugUtilsMessengerEXT(instance, createInfo { severity, types, data ->
      calls += listOf(severity, types, data)
    })

    assertEquals(VK_FALSE, send(messenger.nativePointer, "first"))
    vkDestroyDebugUtilsMessengerEXT(instance, messenger)

    val message = VulkanDebugUtilsMessengerCallbackDataEXT(messageIdNumber = 1, message = "first")
    val expected =
      listOf(VulkanDebugUtilsMessageSeverityFlagsEXT.Error, VulkanDebugUtilsMessageTypeFlagsEXT.Validation, message)
    assertEquals(listOf(expected), calls)
  }

  @Test
  fun `an exception of a callback is logged`() {
    val appender = CollectingAppender()
    KotlinLoggingConfiguration.direct.appender = appender
    val messenger = vkCreateDebugUtilsMessengerEXT(instance, createInfo { _, _, _ -> error("broken callback") })

    assertEquals(VK_FALSE, send(messenger.nativePointer, "first"))
    vkDestroyDebugUtilsMessengerEXT(instance, messenger)

    assertEquals("broken callback", appender.events.single().cause?.message)
  }

  @Test
  fun `an exception of the logging does not reach Vulkan`() {
    KotlinLoggingConfiguration.direct.appender = object : Appender {
      override fun log(loggingEvent: KLoggingEvent) = error("broken appender")
    }
    val messenger = vkCreateDebugUtilsMessengerEXT(instance, createInfo { _, _, _ -> error("broken callback") })

    assertEquals(VK_FALSE, send(messenger.nativePointer, "first"))
    vkDestroyDebugUtilsMessengerEXT(instance, messenger)
  }

  @Test
  fun `the callback is kept until the messenger is destroyed`() {
    val (messenger, received) = messengerWithMessages(instance)

    assertEquals(VK_FALSE, send(messenger.nativePointer, "first"))
    assertTrue(isInMemory(received))

    vkDestroyDebugUtilsMessengerEXT(instance, messenger)
    assertFalse(isInMemory(received))
  }

  @Test
  fun `the callback is released if the messenger cannot be created`() {
    creationResult = VK_ERROR_OUT_OF_HOST_MEMORY

    val received = messagesOfFailedMessenger()

    assertFalse(isInMemory(received))
  }

  @Test
  fun `the callback of a messenger is released with the instance`() {
    val instance = vkCreateInstance(newLoader(), instanceCreateInfo { _, _, _ -> })
    val (messenger, received) = messengerWithMessages(instance)

    vkDestroyInstance(instance)

    assertFalse(isInMemory(received))
    nativeHeap.free(messenger.nativePointer.rawValue)
  }

  @Test
  fun `the callback of an instance gets the messages of its creation and destruction`() {
    val texts = mutableListOf<String?>()
    val createInfo = instanceCreateInfo { _, _, data -> texts += data.message }

    vkDestroyInstance(vkCreateInstance(newLoader(), createInfo))

    assertEquals(listOf<String?>("create", "destroy"), texts)
  }

  @Test
  fun `the callback of an instance gets the messages of a failed creation`() {
    creationResult = VK_ERROR_OUT_OF_HOST_MEMORY
    val texts = mutableListOf<String?>()
    val createInfo = instanceCreateInfo { _, _, data -> texts += data.message }

    assertFailsWith<VulkanException> { vkCreateInstance(newLoader(), createInfo) }

    assertEquals(listOf<String?>("create"), texts)
  }

  @Test
  fun `no messenger can be destroyed`() {
    vkDestroyDebugUtilsMessengerEXT(instance, null)

    assertTrue(destroyedNothing)
  }

  @Test
  fun `a messenger needs the extension`() {
    val failure = assertFailsWith<IllegalStateException> {
      vkCreateDebugUtilsMessengerEXT(instanceHandle(80), createInfo { _, _, _ -> })
    }

    assertContains(failure.message.orEmpty(), VK_EXT_DEBUG_UTILS_EXTENSION_NAME)
  }

  @Test
  fun `instances with callbacks are created and destroyed on several threads`() {
    // the heap returns the addresses of destroyed instances to other threads
    val workers = List(4) { Worker.start() }

    val textCounts = workers.map { worker ->
      worker.execute(TransferMode.SAFE, { }) {
        val texts = mutableListOf<String?>()
        repeat(500) {
          val createInfo = instanceCreateInfo { _, _, data -> texts += data.message }
          vkDestroyInstance(vkCreateInstance(VulkanLoader(instanceFunction), createInfo))
        }
        texts.groupingBy { it }.eachCount()
      }
    }.map { it.result }
    workers.forEach { it.requestTermination().result }

    assertEquals(List(4) { mapOf<String?, Int>("create" to 500, "destroy" to 500) }, textCounts)
  }

  /** The callback is only referenced by the messenger when the function returns. */
  private fun messengerWithMessages(
    instance: VulkanInstanceHandle,
  ): Pair<VulkanDebugUtilsMessengerEXTHandle, WeakReference<ReceivedMessages>> {
    val received = ReceivedMessages()
    val createInfo = createInfo { _, _, data -> received.texts += data.message }
    return vkCreateDebugUtilsMessengerEXT(instance, createInfo) to WeakReference(received)
  }

  private fun messagesOfFailedMessenger(): WeakReference<ReceivedMessages> {
    val received = ReceivedMessages()
    val createInfo = createInfo { _, _, data -> received.texts += data.message }
    assertFailsWith<VulkanException> { vkCreateDebugUtilsMessengerEXT(instance, createInfo) }
    return WeakReference(received)
  }

  /** Collects the garbage first; only a function of its own leaves no reference to the messages on the stack. */
  private fun isInMemory(messages: WeakReference<ReceivedMessages>): Boolean {
    GC.collect()
    return messages.value != null
  }

  /** A loader that has not loaded its functions yet. */
  private fun newLoader() = VulkanLoader(FakeVulkan.loader.vkGetInstanceProcAddr)
}

/** Unlike [FakeVulkan], it can be used by several threads. */
private val instanceFunction: PFN_vkGetInstanceProcAddr = staticCFunction { _, name ->
  when (checkNotNull(name).toKString()) {
    "vkCreateInstance" -> createInstance.reinterpret()
    "vkDestroyInstance" -> destroyInstance.reinterpret()
    else -> null
  }
}

private fun createInfo(userCallback: VulkanDebugUtilsMessengerCallbackEXT) = VulkanDebugUtilsMessengerCreateInfoEXT(
  messageSeverity = VulkanDebugUtilsMessageSeverityFlagsEXT.Error,
  messageType = VulkanDebugUtilsMessageTypeFlagsEXT.Validation,
  userCallback = userCallback,
)

private fun instanceCreateInfo(userCallback: VulkanDebugUtilsMessengerCallbackEXT) = VulkanInstanceCreateInfo(
  enabledExtensionNames = listOf(VK_EXT_DEBUG_UTILS_EXTENSION_NAME),
  next = listOf(createInfo(userCallback)),
)
