package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.uuid.Uuid

/** Identifies a physical device, also in other processes and APIs. */
inline value class VulkanDeviceUuid(val value: Uuid)
