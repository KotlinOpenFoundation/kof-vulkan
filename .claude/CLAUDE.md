# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Kotlin Multiplatform Native bindings for Vulkan.
Part of the Kotlin Open Foundation; the sibling project `kof-glfw` has the same structure and conventions.

Three-tier API design:
1. **C interop** — 1:1 bindings to the Vulkan C API
2. **Wrapper** — Thin type-safe wrapper around the C bindings (in progress)
3. **Kotlin API** — Kotlin-first idiomatic API (planned)

## Build Commands

Built with [Kotlin Toolchain](https://kotlin-toolchain.org/) (Alpha, version pinned in the `kotlin`/`kotlin.bat` wrappers).

```bash
./kotlin build -p <platform> # mingwX64, linuxX64, linuxArm64 or macosArm64
./kotlin test                # Run tests for the current platform
./kotlin check detekt        # Static analysis of all modules (configuration: detekt.yml)
```

On Windows use `kotlin.bat`.

## Architecture

### Module Structure

- **`kof-vulkan-interop`** — C bindings generated from the Vulkan headers.
  - Package: `io.github.kotlinopenfoundation.vulkan.cinterop`.
- **`plugins/vulkan-headers`** — Kotlin Toolchain plugin (`jvm/amper-plugin`)
  that downloads the Vulkan headers and generates the cinterop definition.
- **`plugins/detekt`** — Kotlin Toolchain plugin that registers the `detekt` check,
  enabled for the library modules by the module template and for `plugins/vulkan-headers` by its `module.yaml`.
- **`kof-vulkan-wrapper`** — Type-safe wrapper, generated from the Vulkan registry; in progress.
  - Package: `io.github.kotlinopenfoundation.vulkan.wrapper`, design: `docs/wrapper-design.md`.
  - `api/` of each wrapper module contains its API for reviews:
    after changing it, run `sh .github/scripts/update-api-dump.sh`,
    CI fails if the files are outdated
- **`kof-vulkan-debug-wrapper`** — Adds the extension `VK_EXT_debug_utils`, in the same packages.
  - Such a module names its `feature` in `module.yaml`; `VulkanFeature` in the generator lists the extensions of each.
- **`kof-vulkan-swapchain-wrapper`** — Adds the extensions `VK_KHR_surface` and `VK_KHR_swapchain` in the same way.
- **`kof-vulkan-wrapper-testing`** — Fake driver, and access to a real one with the validation layers,
  for the tests of the wrapper modules; not published.
- **`plugins/vulkan-wrapper-generator`** — Kotlin Toolchain plugin that generates the wrapper from `vk.xml`,
  which `vulkan-headers` copies to `build/deps/vulkan/registry`.
- `kof-vulkan-kotlin` is planned (commented out in `project.yaml`).

### C Interop

- `vulkan.def` is not in the repo: the `provideVulkanHeaders` task generates it;
  edit `vulkanDefinition` in `plugins/vulkan-headers/src/provideVulkanHeaders.kt` to change it
- The version of the headers is `plugins.vulkan-headers.version` in `kof-vulkan-interop/module.yaml`;
  their hash `sha256` next to it has to be updated too, the failing build prints the new one
- `VK_NO_PROTOTYPES` is defined, so the bindings contain only the `PFN_*` types of the Vulkan functions
  and applications do not have to link the Vulkan loader
- Vulkan handles point to forward-declared structs, which cinterop puts into the shared package `cnames.structs`,
  so they are compatible with the handles in the bindings of other libraries, such as `kof-glfw`.
  Struct types are not: every cinterop module that includes `vulkan.h` generates its own
- Do not add `cnames.structs` typealiases: they shadow the cinterop forward declarations

### Build Configuration

- Shared settings of the library modules (Kotlin version, power assert, publishing, repositories):
  `templates/published-library.module-template.yaml`, applied by each `module.yaml`
- detekt runs without type information, as it cannot read Kotlin/Native libraries:
  rules needing it, such as the one for `!!`, are silently skipped
- Publishing version: CI sets `settings.publishing.version` in the module template
  from the latest `vX.Y.Z` git tag via `.github/scripts/set-version-from-git.sh`
- Publishing only works on macOS; GitHub Packages credentials are in git-ignored `local.properties`

### Code

- Comments explain why, briefly; match the density and tone of the surrounding code.
  Comments and Markdown prose have one sentence per line, of at most 120 columns.

### CI

GitHub Actions (`.github/workflows/build.yaml`)
- One job per host platform (Windows, Linux x64, macOS), each building and testing it
- Windows and Linux x64 install a software driver and the validation layers;
  `KOF_REQUIRE_VULKAN` and `KOF_REQUIRE_VALIDATION` make the tests fail instead of skipping what needs them
- The Linux x64 job also runs the tests of the plugins, which are JVM modules, and checks the API dump
- `code-quality` job: runs detekt and uploads its findings to GitHub code scanning
- `dependency-submission` job: submits the runtime dependencies of the library modules and the Vulkan headers to GitHub
  on pushes to `main`, as GitHub cannot read the module files of Kotlin Toolchain
  (`.github/scripts/create-dependency-snapshot.py`)
- Linux arm64: the test binary is linked on x64 and runs on `ubuntu-24.04-arm`,
  as Kotlin/Native has no Linux arm64 host compiler
- `publish` job (macOS, not for pull requests): pushes to `main` publish a `-SNAPSHOT`,
  GitHub releases the version of their `vX.Y.Z` tag

## For AI Assistants

All contributions go through code review before being merged:
- Do not push, merge, or create PRs without explicit human instruction.
- Flag uncertainty rather than guessing.
- Prefer minimal, focused changes over broad refactoring.
- Follow existing code conventions and patterns.
- Cover all code paths with meaningful tests.
