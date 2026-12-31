package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.uuid.Uuid

/**
 * Identifies a physical device, also in other processes and APIs.
 *
 * @param value The 16 bytes of the array in Vulkan.
 */
inline value class VulkanDeviceUuid(val value: Uuid)
