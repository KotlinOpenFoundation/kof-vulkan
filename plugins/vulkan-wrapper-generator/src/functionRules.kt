package io.github.kotlinopenfoundation.vulkan.generator

private const val BLOCKS_THREAD = "It blocks the thread, and canceling a coroutine does not interrupt it."

/** Functions that only the wrapper itself calls, to load all others. */
internal val hiddenFunctions = setOf("vkGetDeviceProcAddr", "vkGetInstanceProcAddr")

/** Functions that are called before there is an instance, so without a handle. */
private val globalFunctions = setOf(
  "vkCreateInstance",
  "vkEnumerateInstanceExtensionProperties",
  "vkEnumerateInstanceLayerProperties",
  "vkEnumerateInstanceVersion",
)

internal val handWrittenFunctions = setOf(
  // several pipelines can fail independently
  "vkCreateComputePipelines",
  "vkCreateGraphicsPipelines",
  // the new handles need the version and the enabled extensions
  "vkCreateDevice",
  "vkCreateInstance",
  // what Vulkan uses until then is released afterwards
  "vkDestroyDebugUtilsMessengerEXT",
  "vkDestroyInstance",
  // Vulkan uses the callback until the messenger is destroyed
  "vkCreateDebugUtilsMessengerEXT",
  // an old loader without this function has a known version
  "vkEnumerateInstanceVersion",
  // the handles in the structs need the instance
  "vkEnumeratePhysicalDeviceGroups",
  // an object is passed as its type and address
  "vkGetPrivateData",
  "vkSetPrivateData",
  // the mapped memory is not copied
  "vkMapMemory",
  "vkMapMemory2",
  // data without a type
  "vkCmdPushConstants",
  "vkCmdPushDescriptorSetWithTemplate",
  "vkCmdUpdateBuffer",
  "vkGetPipelineCacheData",
  "vkGetQueryPoolResults",
  "vkUpdateDescriptorSetWithTemplate",
)

/** What applications have to know about a function. */
internal val functionComments = mapOf(
  "vkBeginCommandBuffer" to
    "Each coroutine that records commands needs its own command pool, as coroutines on one thread can interleave.",
  "vkDeviceWaitIdle" to BLOCKS_THREAD,
  "vkQueueWaitIdle" to BLOCKS_THREAD,
  "vkWaitForFences" to "$BLOCKS_THREAD\nThe timeout is in nanoseconds.",
  "vkWaitSemaphores" to "$BLOCKS_THREAD\nThe timeout is in nanoseconds.",
)

/** Fails if a rule belongs to none of the [functions] of all features, or if one of them has an unknown handle. */
internal fun checkFunctionRules(functions: List<VulkanFunction>) {
  val rules = hiddenFunctions + globalFunctions + handWrittenFunctions + functionComments.keys
  val unknown = rules - functions.map { it.name }.toSet()
  check(unknown.isEmpty()) { "Vulkan has no functions $unknown, for which the generator has rules" }

  val withoutHandle = functions.filter { it.owner == VulkanFunctionOwner.Loader }.map { it.name }
  val unexpected = withoutHandle - globalFunctions - hiddenFunctions
  check(unexpected.isEmpty()) { "The functions $unexpected do not start with a handle that the generator knows" }
}
