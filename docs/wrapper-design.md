# Design of the Vulkan wrapper

Status: steps 1 to 3 are done, and the README of step 4.

The wrapper is the second tier of `kof-vulkan`: a thin type-safe layer above `kof-vulkan-interop`.
It follows `kof-glfw-wrapper` (functions named like the C functions, typed handles, exceptions, no C types in the API)
and differs where Vulkan requires it, see [Differences from kof-glfw](#differences-from-kof-glfw).

## Decisions

| Topic      | Decision                                                                       |
|------------|--------------------------------------------------------------------------------|
| Production | Generated from `vk.xml` during the build, special cases are hand-written       |
| Structs    | Read-only data classes, copied into a scratch buffer per thread during a call  |
| Enums      | Inline value classes with named constants                                      |
| Extensions | One module per feature, not per extension                                      |

### Alternatives considered

- **Hand-written wrapper**, as in `kof-glfw`: the core alone has 234 functions and 331 structs,
  and every header update would be manual work.
- **Builder lambdas writing directly into native structs**: they need fewer rules, no copying, and are faster.
  But a forgotten required member is not a compile error, and values cannot be stored, compared or reused.
  They can be added later for single functions, if a benchmark shows the need.
- **Enum classes**: they cannot represent values of newer drivers, and other modules cannot add constants.
- **Full value classes** of Kotlin 2.5 for structs: hardly faster on Kotlin/Native,
  and every application would need the experimental compiler flag.
- **[Companion blocks](https://kotlinlang.org/docs/whatsnew25.html)** of Kotlin 2.5 instead of companion objects:
  they are experimental, and every application would need the compiler flag.
  The constants of extension modules would become companion extensions,
  which make the compiler produce pre-release binaries that other projects may not be able to use.
  Once both are stable, enums, flags and hand-written types can switch, preferably before version 1.0,
  as applications have to be recompiled and extensions of `.Companion` in them break.
  Structs with a `VulkanChainKey` and function tables keep their companion objects,
  as companion blocks cannot implement interfaces or be used as values.
- **Committed generated sources**: about 20,000 lines; a dump of the API is reviewed instead.

## Example

```kotlin
val loader = VulkanLoader.open()
val instance = vkCreateInstance(
  loader,
  VulkanInstanceCreateInfo(applicationInfo = VulkanApplicationInfo(apiVersion = VulkanApiVersion.V1_3)),
)
val physicalDevice = vkEnumeratePhysicalDevices(instance).first()
val device = vkCreateDevice(
  physicalDevice,
  VulkanDeviceCreateInfo(
    queueCreateInfos = listOf(
      VulkanDeviceQueueCreateInfo(queueFamilyIndex = VulkanQueueFamilyIndex(0u), queuePriorities = listOf(1f)),
    ),
    next = listOf(VulkanPhysicalDeviceVulkan13Features(synchronization2 = true, dynamicRendering = true)),
  ),
)
val buffer = vkCreateBuffer(
  device,
  VulkanBufferCreateInfo(
    size = 1024u,
    usage = VulkanBufferUsageFlags.VertexBuffer + VulkanBufferUsageFlags.TransferDst,
    sharingMode = VulkanSharingMode.Exclusive,
  ),
)

vkDestroyBuffer(device, buffer)
vkDestroyDevice(device)
vkDestroyInstance(instance)
```

On macOS, the Vulkan loader lists MoltenVK only if the instance is created with the extension
`VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME`
and the flag `VulkanInstanceCreateFlags.EnumeratePortability`.

## Modules

| Module                             | Content                                                  |
|------------------------------------|----------------------------------------------------------|
| `kof-vulkan-wrapper`               | Vulkan 1.0 to 1.4 core, `VK_KHR_portability_enumeration` |
| `kof-vulkan-swapchain-wrapper`     | `VK_KHR_surface`, `VK_KHR_swapchain`                     |
| `kof-vulkan-debug-wrapper`         | `VK_EXT_debug_utils`                                     |
| `kof-vulkan-wrapper-testing`       | Fake driver and access to a real one, not published      |
| `plugins/vulkan-wrapper-generator` | The generator, applied by each wrapper module            |

These modules are the first release; others, e.g. for ray tracing, can follow.
The extensions creating surfaces are platform-specific and not wrapped:
a surface comes from GLFW or from a native pointer.

All modules use the bindings of `kof-vulkan-interop`, which already contain every cross-platform extension.
A module only names its feature:

```yaml
dependencies:
  - //kof-vulkan-wrapper: exported

plugins:
  vulkan-wrapper-generator:
    enabled: true
    feature: swapchain
```

One table in the generator assigns each extension to one feature.
Each feature depends on the core and on no other one.
It cannot be split over the `module.yaml` files, as a plugin does not see the settings of other modules.
The generator fails if a member or parameter needs a type that neither its module nor a dependency provides.

### Why one module per feature

- A module per extension would mean hundreds of modules, each published for four platforms.
- A module per vendor tag (KHR, EXT, NV, ...) is impossible,
  as the types of these groups reference each other in cycles.
- The core never references extension types, and single extensions have no cycles,
  so extensions can be grouped by feature as needed.

An extension adds to the core in three ways, which each work from another module:

- **Constants of core enums**, e.g. `VK_IMAGE_LAYOUT_PRESENT_SRC_KHR`: extension properties of the companion object,
  so `VulkanImageLayout.PresentSrc` reads like a core constant but needs an import.
- **Structs for `pNext` chains**: implement the public interface of the extended struct.
  The core declares these interfaces for all modules, as some core structs also extend extension structs,
  e.g. `VkImageFormatListCreateInfo` extends `VkSwapchainCreateInfoKHR`.
  `@SubclassOptInRequired` prevents that applications implement them.
- **Functions**: come from a function table of their module, which the handle loads on first use.
  Loading is thread-safe, as command buffers are recorded on several threads.

If no module contains an extended struct, the generator leaves out the combination and reports it,
see [API dump](#api-dump).

All modules use the same packages, so a type keeps its import when Vulkan promotes it to the core.
They are released together and must be used with the same version.

## Types

### Handles

Vulkan has two kinds of handles, and the wrapper maps them differently:

- **Dispatchable** (`VkInstance`, `VkPhysicalDevice`, `VkDevice`, `VkQueue`, `VkCommandBuffer`):
  final classes such as `VulkanDeviceHandle` with the pointer and the function tables.
  They are equal if their pointers are equal.
- **Other handles** (`VkBuffer`, `VkImage`, ...): inline value classes like in `kof-glfw`, e.g. `VulkanBufferHandle`.

All functions except `vkCreateInstance` and the three `vkEnumerateInstance*` functions take a dispatchable handle first,
so no global function table is needed, and several instances and devices can be used at once.

All handles implement the interface `VulkanObject` with their object type.
Functions and structs that take any object, such as `vkSetPrivateData` and `VkDebugUtilsObjectNameInfoEXT`,
have a parameter of this type instead of an object type and a number, which could contradict each other.

Handles can be created from native pointers, for use with other libraries.
Dispatchable handles need more than the pointer, see [Loading functions](#loading-functions):

| Handle                   | Created from                                                             |
|--------------------------|--------------------------------------------------------------------------|
| Instance                 | pointer, `VulkanLoader`, requested Vulkan version and enabled extensions |
| Physical device          | pointer, instance                                                        |
| Device                   | pointer, physical device, enabled extensions                             |
| Queue and command buffer | pointer, device                                                          |

### Enums and flags

In the bindings all enums are `UInt`, so passing a `VkImageLayout` as a `VkFormat` compiles.
The wrapper generates an inline value class per enum.
A value the wrapper does not know, e.g. from a newer driver, is kept, and `toString` prints its number.

`VkBufferUsageFlags` and `VkBufferUsageFlagBits` become one class `VulkanBufferUsageFlags` with `+`, `-` and `in`.
All flags have the constant `None`, also if Vulkan does not define one.
Reserved flags such as `VkDeviceCreateFlags` have a class too, as later versions may add constants.

The names of the constants follow these rules:

- The prefix of the enum and `_BIT` are dropped, and the words are written in Pascal case: `TransferDstOptimal`.
- Letters after a digit stay capital: `R8G8B8A8Unorm`.
- Two numbers are separated by an underscore: `G8B8R8_2Plane420Unorm`.
- A name that would start with a digit keeps the last word of its type, for flags the word before `Flags`:
  `VulkanImageType.Type2D` and `VulkanSampleCountFlags.Count1`.
- `KHR` is dropped and other vendor suffixes are kept, as for types.
  A suffix that is the whole name stays, as in `VK_VENDOR_ID_MESA`.
- Constants that the registry marks as an alias of another one are left out.

The generator fails if two constants of an enum get the same name.

### Constants, indices and versions

Some constants, such as `VK_QUEUE_FAMILY_IGNORED`, belong to no enum, and the members using them are plain numbers.
Indices with special values become inline value classes, so that they cannot be mixed up:
`VulkanQueueFamilyIndex` (`Ignored`, `External`), `VulkanSubpassIndex` (`External`),
and `VulkanAttachmentIndex`, `VulkanInputAttachmentIndex` and `VulkanColorAttachmentLocation` (`Unused`).

`VulkanApiVersion` is an inline value class with variant, major, minor and patch, which replaces the C macros.
It is created from these numbers and has the constants `V1_0` to `V1_4`.
The versions of applications, engines and drivers stay `UInt`, as Vulkan does not define their format.

The registry types all of these as plain numbers,
so a table in the generator lists the members and parameters with these types.

Other constants, e.g. `VK_WHOLE_SIZE` and `VK_KHR_SWAPCHAIN_EXTENSION_NAME`,
are top-level constants with their C names, like the functions.
The sizes of C arrays, e.g. `VK_MAX_DESCRIPTION_SIZE`, are left out,
as strings, lists and arrays have their own size.
The generator fails if a constant of its features is neither in the wrapper nor in the list of those left out.

### Structs

- The constructor has the members in the order of C, with `next` as the last one.
  The order does not depend on default values, so that it stays the same if a member becomes optional.
  Named arguments are recommended.
- `sType` is not part of the API.
- `VkBool32` becomes `Boolean`, character arrays become `String`, pointers to single numbers become nullable numbers.
- Function pointers are not exposed.
- Unions become sealed interfaces, e.g. `VulkanClearValue` with `Color` and `DepthStencil`.
- Handles that the registry marks as optional are nullable, also as elements of lists.
  Handles that it only marks as not validated automatically (`noautovalidity`) may have to be null in some cases,
  e.g. `VkBindImageMemoryInfo.memory`: lists in the generator decide for each of them.

**Default values.** Members without a default value are required.
Default values have:

- members the registry marks as optional, and lists whose count is optional
- `Boolean` members, which are `false`
- members in a list of the generator, whose default turns a feature off or leaves it unused,
  e.g. blend factors, component mappings, `basePipelineIndex`, and `Ignored` for the queue families of barriers

Another list removes defaults that are valid, but silently have no effect:
without `colorWriteMask` nothing is drawn,
and nothing is synchronized without the stage masks of barriers and subpass dependencies,
or the stage mask and value of `VkSemaphoreSubmitInfo`.
Without access masks they only order the execution, so `None` has to be written for this.
The default `Load` of `stencilLoadOp` is not valid for a stencil format with the initial layout `Undefined`,
but the validation layers report it, while `DontCare` would silently lose the stencil values.

**Lists and counts.** A pointer with a length becomes a `List`, and the count is derived from it.
Some structs do not follow this rule, and have rules in the generator or are written by hand:

| Case                                              | Example                        | Mapping                               |
|---------------------------------------------------|--------------------------------|---------------------------------------|
| The count matters without a list                  | `VkDescriptorSetLayoutBinding` | explicit count and optional list      |
| The list can only be missing with a flag          | `VkFramebufferCreateInfo`      | explicit count, the flag is checked   |
| Several lists share a count                       | `VkSubmitInfo`                 | lists that must have the same size    |
| The list depends on another member                | `VkWriteDescriptorSet`         | sealed type                           |
| The size is computed                              | `VkShaderModuleCreateInfo`     | `UIntArray`                           |
| The registry marks a required list as optional    | `VkDeviceQueueCreateInfo`      | normal list                           |
| Vulkan fills lists of a struct with two calls     | `VkPhysicalDeviceVulkan14Properties` | lists, the wrapper calls it twice |

The variants of `VkWriteDescriptorSet` are images, buffers, texel buffers, and data in the chain with an explicit count,
which inline uniform blocks need.

The wrapper checks the size of lists that share a count, that have an explicit count,
and of the sample mask, which depends on the number of samples; the same applies to lists of functions.
Otherwise the driver would read beyond the shorter list, and only the wrapper knows the sizes.

Arrays such as `UIntArray` are used only for large or frequent numbers, as they avoid an object per element.
Classes with arrays compare them by content, like `GlfwImage` in `kof-glfw`.

Data without a size, e.g. `VkMemoryToImageCopy.pHostPointer`, is a native pointer that needs the opt-in.
These structs are no data classes, as their `copy` would not need it.

**Arrays of fixed size.** A list would accept a wrong number of values, so they become:

- small data classes, e.g. `VulkanBlendConstants(red, green, blue, alpha)`, a start and an end offset,
  or minimum and maximum
- a `List` with only the valid elements if Vulkan returns them with a count, e.g. `memoryTypes`
- a class per kind of identifier for UUIDs and LUIDs

A table in the generator maps each of them, and the generator fails for one that is missing.

**Chains.** `pNext` becomes `next: List<VulkanDeviceCreateInfoExtension>`,
so only structs that Vulkan allows in this chain compile.
A struct has this property only if the registry contains structs for its chain, also if only extensions have them.
Using a struct twice is not prevented; the validation layers report it.
The chain of a struct inside a chain, e.g. of `VkPhysicalDeviceFeatures2`, is inserted after that struct.

For structs the wrapper does not have, a chain accepts a raw element with a native pointer,
which has to stay valid until the call returns.
It contains a single struct, whose `pNext` the wrapper overwrites to link the chain.
Using it twice in a call is an error, as linking it again would change the other chain.
After the call `pNext` is `null`, as it would point to released memory.
Several threads must not use a raw element at the same time, unlike all other structs.

**Structs filled by Vulkan** are only read, and some, such as features, can also be passed to Vulkan.
The caller names the chained structs to query and gets them from the result by the same name.
A raw element can be queried too; Vulkan then writes into the memory of the application.
This does not work for functions that return a list, whose elements each need a struct.

```kotlin
val properties = vkGetPhysicalDeviceProperties2(physicalDevice, VulkanPhysicalDeviceVulkan13Properties)
val maxSubgroupSize = properties[VulkanPhysicalDeviceVulkan13Properties].maxSubgroupSize
```

**Results in input structs.** Some input structs point to memory that Vulkan writes results to.
Those of `VkPresentInfoKHR` are part of the result of `vkQueuePresentKHR`.
`VkPipelineCreationFeedbackCreateInfo` and `VkBindMemoryStatus` can only be passed as raw elements.

**Read-only, not immutable.** Applications must not change lists and arrays after passing them to a struct.
The wrapper reads the size of a list once and never writes more elements than it allocated,
so a list changed by another thread cannot cause a write beyond the native memory.

### Names

Types have the prefix `Vulkan`, as in `kof-glfw-vulkan-wrapper`, so they do not clash with the C types.
The suffix `KHR` is dropped from type names, which causes no name clashes in the current registry.
The other suffixes are kept, as dropping all of them would let about 50 names clash.
Functions keep their C names including the suffix.

## Functions

| Vulkan                                         | Wrapper                                                      |
|------------------------------------------------|--------------------------------------------------------------|
| Error result                                   | throws `VulkanException` with the `result` and function name |
| Only `VK_SUCCESS` possible                     | no result                                                    |
| Other success codes without output             | returns `VulkanResult`, e.g. `vkWaitForFences`               |
| Plain return value                             | returned, e.g. by `vkGetBufferDeviceAddress`                 |
| Output parameter                               | return value                                                 |
| Array whose size the input determines          | returns a `List`, e.g. `vkAllocateCommandBuffers`            |
| Count and array queried by two calls           | one call returning a `List`, repeated on `VK_INCOMPLETE`     |
| Dispatchable handle as output                  | created with the functions of the device or instance         |
| Optional parameter                             | nullable, with the default value `null`                      |
| `pAllocator`                                   | not exposed, always `null`                                   |

`vkDestroyInstance` and `vkDestroyDevice` do not accept `null`, although Vulkan allows it,
as the handle provides the function.
The surface for querying its formats and present modes has no default value,
as leaving it out needs the extension `VK_GOOGLE_surfaceless_query`.

`void*` data of functions and structs is mapped by one rule.
With a size, e.g. in `vkCmdPushConstants`, it is a `ByteArray`, or a pointer in an opt-in overload.
Without a size the wrapper cannot copy it, so there is only the opt-in pointer:
this concerns descriptor updates with templates, `VkMemoryToImageCopy` and `VkImageToMemoryCopy`.

All functions are in files marked with `@MustUseReturnValues`,
so the compiler warns applications that ignore e.g. the timeout of `vkWaitForFences` or lose a created object.

`vkGetQueryPoolResults` returns the data together with the `VulkanResult`,
as with `VK_NOT_READY` a part of the results can be available.
The data can be converted to numbers of 32 or 64 bits, depending on the flags of the call.

As `pAllocator` is always `null`, objects created with an allocator elsewhere,
e.g. by `glfwCreateWindowSurface`, must not be destroyed with the wrapper.

Except for the sizes of lists, the space for query results in memory of the wrapper,
and zero characters in text, which would cut it off,
the wrapper does not validate calls, and it does not track lifetimes:
that is the task of the validation layers and of the planned `kof-vulkan-kotlin`.

### Swapchains

An out-of-date swapchain is an expected outcome, not an error.
`vkAcquireNextImageKHR` and `vkAcquireNextImage2KHR` therefore return a sealed type:
`Acquired` with the image index and whether the swapchain is suboptimal, `OutOfDate`, `Timeout` or `NotReady`.

`vkQueuePresentKHR` returns a `VulkanResult` for each swapchain, also if it is out of date or its surface was lost,
as the other swapchains were presented nevertheless.
It throws only for a lost device, a lack of memory, and errors that no swapchain has.
Drivers can store the first two for a single swapchain, so the others may have been presented nevertheless.

### Pipelines

Vulkan creates several pipelines in one call and tries all of them, even if some fail.
If the call fails, the wrapper destroys the pipelines that were created before it throws, as they would be lost.

Pipelines can also be missing because they would have to be compiled (`VK_PIPELINE_COMPILE_REQUIRED`),
but only if the application requested this with a flag.
`vkCreateGraphicsPipelines` and `vkCreateComputePipelines` return handles that are not null and treat it as an error.
`vkCreateGraphicsPipelinesOrNulls` and `vkCreateComputePipelinesOrNulls` return `null` for the missing pipelines.

### Mapped memory

`vkMapMemory` and `vkMapMemory2` return a `VulkanMappedMemory`,
which copies arrays or parts of them to and from the mapped range and checks its bounds.
They therefore need an explicit size and reject `VK_WHOLE_SIZE`.
The object does not know when the memory is unmapped, as the wrapper does not track lifetimes.

### Opt-in annotations

- `@VulkanNativeInterop`, like `@GlfwNativeInterop` in `kof-glfw`, marks the API for applications that uses C types:
  native pointers of handles, mapped memory and data, handles from native pointers, and raw chain elements.
- `@VulkanModuleApi` marks what the extension modules need from the core: function tables, copying of structs
  and the scratch buffer.
  It has to be public, as Kotlin's `internal` ends at the module.
  Using it without opt-in is an error, it is not meant for applications, and it may change in every release.

## Vulkan loader

`VulkanLoader` replaces the handle for the four functions without one.
It uses a given `vkGetInstanceProcAddr`, e.g. from GLFW, or opens the Vulkan loader of the system:

| Platform | Library             | Search                                                           |
|----------|---------------------|------------------------------------------------------------------|
| Windows  | `vulkan-1.dll`      | only the system directory, so that no planted DLL is loaded      |
| Linux    | `libvulkan.so.1`    | default search of the system                                     |
| macOS    | `libvulkan.1.dylib` | `/usr/local/lib` (system-wide Vulkan SDK), the directory of Homebrew, default search |

The default search of macOS can include the current directory, so it comes last.
The library is never unloaded, as handles and driver threads may outlive the `VulkanLoader` object.
If the system does not have it, `VulkanLoader.open` throws `VulkanLoaderNotFoundException`,
so that applications can fall back to something else.

### Loading functions

Functions of a device are loaded with `vkGetDeviceProcAddr`, which skips the dispatch of the Vulkan loader.
For the device functions of instance extensions, such as `vkSetDebugUtilsObjectNameEXT`,
`vkGetInstanceProcAddr` is the fallback, as older loaders may not return them for a device.

A returned address does not mean that the function may be called:
drivers may return addresses for functions of a later Vulkan version than the application requested.
The version and the extensions therefore decide which function is loaded:

| Functions of    | Vulkan version                                      | Extensions                                       |
|-----------------|-----------------------------------------------------|--------------------------------------------------|
| Instance        | requested by the application                        | enabled for the instance                         |
| Physical device | the lower of the requested one and that of the physical device | enabled for the instance, or supported by the physical device |
| Device          | the same as for its physical device                 | enabled for the device or its instance           |

Physical device functions of device extensions cannot require an enabled extension, as there is no device yet.

The loaded function is

1. the core function, if the version contains it
2. otherwise the first function that the registry defines as its alias and whose extension is available,
   e.g. `vkCmdPipelineBarrier2KHR` for `vkCmdPipelineBarrier2` on a Vulkan 1.2 device
3. otherwise none

A function that the driver does not have, although its version or extension is available, is skipped in this order.

The generator takes all aliases, extensions and their `depends` conditions from the registry,
as an alias can come from several extensions, and a function can need more than its extension.
The version and the extensions of a physical device are read from the driver when its first function is used,
the extensions only if a function needs them.

Calling a function without an address throws `IllegalStateException`,
whose message names the function and the extension or Vulkan version to enable.
Applications can ask the handle whether a function is available: `device.supportsFunction("vkCmdPipelineBarrier2")`.
A name that the core does not have is an error, so that a typo is not mistaken for a missing function.
`vkEnumerateInstanceVersion` returns Vulkan 1.0 if it is missing, as only loaders of Vulkan 1.0 do not have it.

## Debug messages

The callback of `VK_EXT_debug_utils` is a Kotlin lambda.
Vulkan may call it from any thread and in the middle of another call.

- It always returns `VK_FALSE` to Vulkan, as the specification recommends for applications.
- Its exceptions are logged with `kotlin-logging`, as in `kof-glfw`, and not rethrown:
  they must not propagate through C frames,
  and rethrowing them after e.g. `vkCreateBuffer` would lose the created buffer.
- The KDoc states that it must not call Vulkan, which the specification forbids.
- It gets the objects of a message as their type, number and name, not as `VulkanObject`:
  Vulkan sends messages about an instance before its handle exists, and about types of unknown modules.

The core has a registry of resources that belong to an instance, in which the debug module puts the lambdas.
Its key is the native pointer, so several handles of the same instance share their lambdas:

- The lambda of a messenger is released when the messenger is destroyed.
- `VkDebugUtilsMessengerCreateInfoEXT` can also be in the chain of `VkInstanceCreateInfo`,
  to get the messages of `vkCreateInstance` and `vkDestroyInstance`.
  This lambda first belongs to the call: it is released if `vkCreateInstance` fails,
  and otherwise handed over to the registry.
- The entry of an instance is removed from the registry before `vkDestroyInstance`,
  and its lambdas are released after it returned.
  If the entry was removed afterwards, another thread could already have created an instance with the same address.

## Native memory of parameters

Vulkan reads the parameter structs of the first release only during the call.
The wrapper writes them into a scratch buffer: 64 KiB of native memory per thread, from which structs are taken
one after the other, and which is reset when the call returns.
`memScoped` would instead allocate every struct on the native heap, which takes longer than filling it.

- It is released in stack order: each call resets it to where the call started, also if the call throws.
  Calls can be nested, e.g. in a callback of a custom layer, and the structs of the outer call have to stay intact.
- Structs that do not fit, e.g. large `ByteArray` data, are allocated on the native heap for this call.
- Memory taken from it is zeroed, as it contains the structs of earlier calls.
- It is allocated at the first call of a thread and freed by a garbage collection after the thread ended.
  The thread-local property is alone in its file, as other properties of the file could initialize it in other threads.
- Functions with a lambda that runs while the buffer is in use are not inline, or the lambda is `crossinline`.
  In a plain `inline` function the lambda could suspend and resume on another thread, which corrupts the structs.

A later module for ray tracing needs separate memory for deferred operations,
whose parameters Vulkan reads after the call returned.

The wrapper has no suspending functions, so it can be called from coroutines.
The KDoc points out that waiting functions block the thread, that canceling a coroutine does not interrupt them,
and that each recording coroutine needs its own command pool, as coroutines on the same thread can interleave.

## Generator

The plugin reads `vk.xml` of the downloaded headers and writes Kotlin sources into the build directory,
so nothing generated is committed.

Its lists and tables name the hand-written items and the mappings the registry does not contain.
It fails for a type of its features that it can neither generate nor find in them, for an index without a Kotlin type,
for two types with the same Kotlin name, also in different modules, and for entries that match nothing in the registry.
Hand-written are the clear values, `VkWriteDescriptorSet`, `VkShaderModuleCreateInfo`,
`VkPhysicalDeviceGroupProperties` and the function that returns it, the loader,
the creation of instances and devices, private data, debug messages, mapped memory, swapchains, pipelines
and the functions with `void*` data.

KDoc is generated from the registry: the comment if there is one, the Vulkan version or extension,
the possible errors, parameters that need external synchronization, and a link to the reference page.

### API dump

As the generated sources are not committed,
reviewers would not see what a new header version or a changed generator does.
Therefore two files are committed for each module, and CI fails if they differ from the built module.
`.github/scripts/update-api-dump.sh` writes them, and they are the same for all platforms:

- The output of `./kotlin tool klib dump-abi`, which also contains the hand-written API.
  The signatures in its comments are removed, as they only repeat the declarations.
- A report of the generator with what the dump does not show:
  names, order and defaults of parameters, the C constant of each enum constant,
  generated functions marked with `@VulkanModuleApi`, and chain combinations and types that were left out.
  Without it, swapping the width and height of a struct would not be visible.

### Verified input

The registry decides which code is published, so a changed download must not go unnoticed.
The version of the headers and one SHA-256 hash are settings of the `vulkan-headers` plugin
in `kof-vulkan-interop/module.yaml`.
The generator needs neither of them, as `vulkan-headers` copies the registry to a path without the version
after checking the hash.

The hash covers a list with the path and hash of `vk.xml` and of each header,
and the build checks it after the download and whenever one of the extracted files was changed.
The archive itself is not hashed, as GitHub does not guarantee that generated archives stay identical.

The generator parses the registry without external entities, accepts only valid identifiers as names
and numbers as versions, and escapes comments, so that text of the registry cannot become code.

## Performance

Recording image barriers with a function that does nothing, wrapper in its own module, release build, Windows x64,
median of 7 rounds with 1,000,000 calls each, measured with a prototype:

| Variant                                    | `memScoped` | Scratch buffer |
|--------------------------------------------|-------------|----------------|
| One barrier, created per call              | 310 ns      | 228 ns         |
| One barrier, reused                        | 191 ns      | 123 ns         |
| Only the call, native struct reused        | 57 ns       | -              |

With the scratch buffer, 1000 calls with one barrier created per call have an overhead of about 0.17 ms.
Functions without structs and lists, such as `vkCmdDraw`, copy nothing.

These numbers leave out the driver, garbage collection and the objects for the elements of lists,
which `vkCmdBindDescriptorSets` and `vkCmdBindVertexBuffers` need many times per frame.
`FrameLoopBenchmark` in the tests of `kof-vulkan-swapchain-wrapper` therefore records 1000 draws per frame
in a frame loop with a real driver, each with a dynamic descriptor set and two vertex buffers, so 3000 calls.
Release build, Windows x64, Intel UHD Graphics 770, median of 300 frames, the range of four runs:

| Variant                                    | Time for recording a frame |
|--------------------------------------------|----------------------------|
| Lists created per call                     | 0.56 to 0.89 ms            |
| Lists reused                               | 0.31 to 0.45 ms            |
| C bindings with reused native arrays       | 0.07 to 0.10 ms            |

The slowest frames took up to 2.9 ms with new lists, and the times of all variants vary together between the runs.
At 60 frames per second, 1000 draws with new lists need 3.4 to 5.3 percent of the time of a frame.
This is acceptable, so there are no additional functions without lists.
Applications with many more draws should reuse the lists, or store the data for all draws in a few buffers.
Creating a list with a single element by `listOf` takes about 0.13 µs, more than twice as long as one with two.

## Tests

- **Generator**: unit tests with small registry fragments, one per mapping rule,
  and for a registry with wrong hashes or invalid names.
- **Wrapper without a driver**: the function tables take their functions from a lambda,
  so a `FakeVulkan` as in `kof-glfw` checks the native structs, results and errors on every machine.
  It only confirms our own reading of the registry, so it does not replace the driver tests.
- **Scratch buffer**: nested calls, calls that throw, structs that do not fit, and several threads.
- **Debug messages**: failing `vkCreateInstance`, and instances created and destroyed on several threads.
- **Wrapper with a driver**: the calls of the example with the validation layers, whose messages fail the test,
  and with the flag for MoltenVK on macOS.
  Skipped without a driver, or failing if `KOF_REQUIRE_VULKAN` is set, as in CI.
- **Minimal renderer** with a swapchain, a pipeline and a barrier: shows whether the default values are practical.
  Its surface is a hidden window on Windows and a headless one (`VK_EXT_headless_surface`) on other platforms.

CI has for this:

- a software Vulkan driver and the validation layers on Windows and Linux x64, as `kof-glfw` does for the driver
- on Windows the Vulkan loader in the system directory, which the installer of the Vulkan SDK does:
  `kof-glfw` puts it next to the test binaries, where `VulkanLoader` does not search
- a check in the Linux arm64 job that each module with tests has a test binary

CI has no Vulkan driver on macOS, so the driver tests have to run manually there before a release.

## Differences from kof-glfw

The reasons for generating the code and for value classes instead of enum classes are in
[Alternatives considered](#alternatives-considered).
In addition:

- Dispatchable handles are classes and not value classes, as they carry their functions.
- There is one exception class with the result and not a sealed class with a subclass per error,
  as extension modules add error codes.

`kof-glfw-vulkan-wrapper` has its own `VulkanInstanceHandle`, `VulkanPhysicalDeviceHandle`, `VulkanSurfaceHandle`
and `VulkanQueueFamilyIndex`.
It should use the types of `kof-vulkan-swapchain-wrapper` instead, which is a breaking change there.
Until then, applications have to convert these handles through their native pointers.

## Steps

1. Hash of the headers, scratch buffer, handle classes, generator for the types of the core
   including chains and the copying of structs, and the API dump.
2. Loader and functions of the core, and `kof-vulkan-debug-wrapper`.
   Top-level constants such as `VK_WHOLE_SIZE`,
   and those of `VK_KHR_portability_enumeration` such as `VulkanInstanceCreateFlags.EnumeratePortability`,
   which the core module contains for macOS.
   The calls of the example run with a real driver and the validation layers in CI.
3. `kof-vulkan-swapchain-wrapper`, the minimal renderer, and the benchmark of a frame loop.
4. README, and the change of `kof-glfw-vulkan-wrapper`.

The first release follows step 4.
Snapshots of the wrapper modules are published only from the end of step 2,
as the types are useless without functions.

## Open risks

- Swapchains were not tried out on macOS, and no multi-GPU system was available for the functions of device groups.
- Kotlin Toolchain is an Alpha, so the API for plugins may change.
- Kotlin Toolchain 0.15.0 leaves the generated sources out of the sources JAR for common code,
  but not out of those for the platforms.
  IDEs may therefore show no sources for most of the wrapper in the common code of applications.
