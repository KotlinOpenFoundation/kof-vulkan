package io.github.kotlinopenfoundation.vulkan.generator

/** Functions that only the wrapper itself calls, to load all others. */
internal val hiddenFunctions = setOf("vkGetDeviceProcAddr", "vkGetInstanceProcAddr")

/** Functions that are called before there is an instance, so without a handle. */
private val globalFunctions = setOf(
  "vkCreateInstance",
  "vkEnumerateInstanceExtensionProperties",
  "vkEnumerateInstanceLayerProperties",
  "vkEnumerateInstanceVersion",
)

/** Fails if a rule belongs to none of the [coreFunctions], or if one of them has an unknown kind of handle. */
internal fun checkFunctionRules(coreFunctions: List<VulkanFunction>) {
  val unknown = hiddenFunctions + globalFunctions - coreFunctions.map { it.name }.toSet()
  check(unknown.isEmpty()) { "The Vulkan core has no functions $unknown, for which the generator has rules" }

  val withoutHandle = coreFunctions.filter { it.owner == VulkanFunctionOwner.Loader }.map { it.name }
  val unexpected = withoutHandle - globalFunctions - hiddenFunctions
  check(unexpected.isEmpty()) { "The functions $unexpected do not start with a handle that the generator knows" }
}
