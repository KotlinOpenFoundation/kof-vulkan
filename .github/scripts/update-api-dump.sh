#!/bin/sh
# Builds the wrapper and writes the API of each module to its directory api, as generated sources are not committed:
#   - abi-dump.txt    declarations of the compiled library, including the hand-written ones
#   - api-report.txt  what the dump does not contain, such as names and default values of parameters
# CI runs it and fails if the committed files differ.
# The files are the same for all platforms, so the platform of the host is enough.
set -eu

cd "$(dirname "$0")/../.."

# every module that applies the generator
modules=$(grep -l '^  vulkan-wrapper-generator:' */module.yaml | xargs -n 1 dirname)
kotlin=./kotlin
case "$(uname -s)-$(uname -m)" in
  MINGW*|MSYS*) kotlin=./kotlin.bat; platform=mingwX64; task=MingwX64 ;;
  Linux-x86_64) platform=linuxX64; task=LinuxX64 ;;
  Darwin-arm64) platform=macosArm64; task=MacosArm64 ;;
  *) echo "Kotlin/Native has no compiler for this host: $(uname -s) $(uname -m)" >&2; exit 1 ;;
esac

# shellcheck disable=SC2086 # an option for each module
"$kotlin" build $(printf -- '-m %s ' $modules) -p "$platform"

output=$(mktemp -d)
trap 'rm -rf "$output"' EXIT

for module in $modules; do
  library="build/tasks/_${module}_compile${task}Debug/$module.klib"
  report="build/tasks/_${module}_generateVulkanWrapper@vulkan-wrapper-generator/api-report.txt"
  "$kotlin" tool klib dump-abi "$library" > "$output/klib.txt"

  # the comments repeat each declaration as a signature, which more than doubles the size
  # the output starts with settings, or with messages of the toolchain if it has to download something
  tr -d '\r' < "$output/klib.txt" | sed -e '1,/^\/\/ Library unique name/d' -e 's| // .*||' > "$output/abi-dump.txt"
  tr -d '\r' < "$report" > "$output/api-report.txt"

  for file in abi-dump.txt api-report.txt; do
    if [ ! -s "$output/$file" ]; then
      echo "The new $file for $library is empty, so $module/api was not changed" >&2
      exit 1
    fi
  done

  # files that are not written anymore would look up to date
  mkdir -p "$module/api"
  rm -f "$module/api"/*.txt
  cp "$output/abi-dump.txt" "$output/api-report.txt" "$module/api"
done
