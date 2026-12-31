package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.uuid.Uuid

/**
 * Identifies the build of a driver, also in other processes and APIs.
 *
 * @param value The 16 bytes of the array in Vulkan.
 */
inline value class VulkanDriverUuid(val value: Uuid)
