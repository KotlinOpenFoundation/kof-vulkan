package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.uuid.Uuid

/**
 * Identifies the pipeline caches that are compatible with a physical device and its driver.
 *
 * @param value The 16 bytes of the array in Vulkan.
 */
inline value class VulkanPipelineCacheUuid(val value: Uuid)
