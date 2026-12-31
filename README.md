# Kotlin Vulkan

[![Build](https://github.com/KotlinOpenFoundation/kof-vulkan/actions/workflows/build.yaml/badge.svg?branch=main)](https://github.com/KotlinOpenFoundation/kof-vulkan/actions/workflows/build.yaml?query=branch%3Amain)
[![Kotlin version](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2FKotlinOpenFoundation%2Fkof-vulkan%2Fmain%2Ftemplates%2Fpublished-library.module-template.yaml&query=%24.settings.kotlin.version&label=Kotlin&logo=kotlin&color=7F52FF)](https://kotlinlang.org)
[![Vulkan version](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2FKotlinOpenFoundation%2Fkof-vulkan%2Fmain%2Fkof-vulkan-interop%2Fmodule.yaml&query=%24.plugins.vulkan-headers.version&label=Vulkan&logo=vulkan&color=A41E22)](https://www.vulkan.org)
[![License](https://img.shields.io/github/license/KotlinOpenFoundation/kof-vulkan)](LICENSE)

Kotlin/Native bindings for [Vulkan](https://www.vulkan.org), the cross-platform graphics and compute API.

## Modules

- `kof-vulkan-interop` - C bindings of the Vulkan types, constants and function pointer types
- `kof-vulkan-wrapper` - type-safe wrapper around the C bindings that maps closely to the Vulkan API
- `kof-vulkan-debug-wrapper` - adds debug messages, object names and labels (`VK_EXT_debug_utils`)
- `kof-vulkan-swapchain-wrapper` - adds surfaces and swapchains (`VK_KHR_surface`, `VK_KHR_swapchain`)
- `kof-vulkan-kotlin` (planned) - Kotlin-first API on top of the wrapper

Supported targets: Windows (`mingwX64`), macOS (`macosArm64`) and Linux (`linuxX64`, `linuxArm64`).

## Getting started

Add the dependency to your Gradle build.
Replace VERSION with the version to use, the same for all modules.

```kotlin
// build.gradle.kts
kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation("io.github.kotlinopenfoundation:kof-vulkan-wrapper:VERSION")
      // only if you need them
      implementation("io.github.kotlinopenfoundation:kof-vulkan-debug-wrapper:VERSION")
      implementation("io.github.kotlinopenfoundation:kof-vulkan-swapchain-wrapper:VERSION")
    }
  }
}

repositories {
  mavenCentral()
  maven {
    url = uri("https://maven.pkg.github.com/kotlinopenfoundation/kof-vulkan")
    // GitHub Packages requires a token with the read:packages scope also for public packages
    credentials {
      username = providers.gradleProperty("gpr.user").get()
      password = providers.gradleProperty("gpr.key").get()
    }
  }
}
```

The libraries are built with Kotlin 2.5.20-Beta1, and older Kotlin compilers may not be able to use them.

Every push to `main` publishes a snapshot, e.g. `0.1.0-SNAPSHOT`, from the same repository.
Snapshots change without notice.

### Using the wrapper

The functions and structs are named like those of Vulkan, but take and return Kotlin types:

```kotlin
import io.github.kotlinopenfoundation.vulkan.wrapper.*
import io.github.kotlinopenfoundation.vulkan.wrapper.functions.*
import io.github.kotlinopenfoundation.vulkan.wrapper.loader.*
import io.github.kotlinopenfoundation.vulkan.wrapper.structs.*

fun main() {
  val loader = VulkanLoader.open()
  val instance = vkCreateInstance(
    loader,
    VulkanInstanceCreateInfo(applicationInfo = VulkanApplicationInfo(apiVersion = VulkanApiVersion.V1_3)),
  )

  vkEnumeratePhysicalDevices(instance).forEach { physicalDevice ->
    val properties = vkGetPhysicalDeviceProperties(physicalDevice)
    println("${properties.deviceName} supports Vulkan ${properties.apiVersion}")
  }

  vkDestroyInstance(instance)
}
```

- `VulkanLoader.open` uses the Vulkan loader of the system, and throws `VulkanLoaderNotFoundException` without one.
- Errors are thrown as `VulkanException`.
  Expected outcomes are returned instead, such as a timeout or a swapchain that is out of date.
- Structs are data classes, and `sType` is set by the wrapper.
  `next` takes the structs that extend another one, e.g. `VulkanPhysicalDeviceVulkan13Features` for creating a device.
- A function fails with an `IllegalStateException` if its Vulkan version or extension is not enabled.
  For functions of the core, `supportsFunction` of the handles tells whether they are available,
  and for those of the other modules, `enabledExtensions` of the instance or device.
  A few of these also need Vulkan 1.1 or another extension, which their KDoc and the exception name.
- The wrapper does not destroy objects, and does not check whether Vulkan is used correctly.
  Enable the layer `VK_LAYER_KHRONOS_validation` for that during development,
  and receive its messages with `kof-vulkan-debug-wrapper`.
- On macOS, create the instance with the extension `VK_KHR_PORTABILITY_ENUMERATION_EXTENSION_NAME`
  and the flag `VulkanInstanceCreateFlags.EnumeratePortability`, as MoltenVK is not found otherwise.
- `@OptIn(VulkanNativeInterop::class)` gives access to the native pointers, to combine the wrapper with other libraries.
  For example, `VulkanLoader(getInstanceProcAddr)` uses the loader of a windowing library,
  and `VulkanSurfaceHandle(surface)` a surface that it created.

The reasons are in the [design of the wrapper](docs/wrapper-design.md),
as are advice for [recording many commands](docs/wrapper-design.md#performance) and a longer
[example](docs/wrapper-design.md#example).

### Using only the C bindings

The module `kof-vulkan-interop` is enough for that.
The bindings contain no Vulkan functions, only their pointer types, so applications don't link the Vulkan loader.
Get `vkGetInstanceProcAddr` from the Vulkan loader or a windowing library such as GLFW,
and load the other functions with it:

```kotlin
import io.github.kotlinopenfoundation.vulkan.cinterop.*
import kotlinx.cinterop.*

@OptIn(ExperimentalForeignApi::class)
fun createInstance(getInstanceProcAddr: PFN_vkGetInstanceProcAddr): VkInstance = memScoped {
  val createInstance: PFN_vkCreateInstance =
    checkNotNull(getInstanceProcAddr(null, "vkCreateInstance".cstr.ptr)) { "vkCreateInstance is not available" }
      .reinterpret()
  val createInfo = alloc<VkInstanceCreateInfo> {
    sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO
  }
  val instance = alloc<VkInstanceVar>()

  val result = createInstance(createInfo.ptr, null, instance.ptr)

  check(result == VK_SUCCESS) { "vkCreateInstance failed with VkResult $result" }
  checkNotNull(instance.value) { "vkCreateInstance returned no instance" }
}
```

Types of platform-specific extensions, such as `VK_KHR_win32_surface`, are not bound.

## Building from source

The project is built with [Kotlin Toolchain](https://kotlin-toolchain.org/) (Alpha).
The `./kotlin` (macOS/Linux) and `kotlin.bat` (Windows) wrapper scripts download the pinned toolchain version.
The `plugins/vulkan-headers` plugin downloads the Vulkan headers into `build/deps/vulkan`;
the Vulkan SDK is not needed.

Build and test the platform of your host:

```bash
# Linux
./kotlin build -p linuxX64
./kotlin test

# macOS
./kotlin build -p macosArm64
./kotlin test

# Windows
kotlin.bat build -p mingwX64
kotlin.bat test
```

Check the code quality with [detekt](https://detekt.dev) (configured in `detekt.yml`), as CI does:

```bash
./kotlin check detekt
```

## Publishing

CI publishes to GitHub Packages:
pushes to `main` publish `X.Y.(Z+1)-SNAPSHOT` (`0.1.0-SNAPSHOT` while there is no tag).
To release `X.Y.Z`, publish a GitHub release with the tag `vX.Y.Z`.

Publishing has to run on macOS, the only host that can build the libraries for all platforms.
To publish manually, put the credentials into a git-ignored `local.properties` file in the project root
(`gpr.user` and `gpr.key` properties) and run `./kotlin publish GitHubPackages`.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md), including the rules for AI-generated code.

## License

This project is distributed under the MIT license, see [LICENSE](LICENSE).
The bindings and the wrapper, including its comments, are generated from the
[Vulkan headers](https://github.com/KhronosGroup/Vulkan-Headers) and the registry `vk.xml` in them,
which are copyrighted by The Khronos Group Inc. and licensed under Apache-2.0 or MIT.
