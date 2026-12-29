package io.github.kotlinopenfoundation.vulkan.wrapper.structs

/**
 * The locally unique identifier of a graphics adapter on Windows, which is valid until the system restarts.
 *
 * @param value The bytes of the `LUID` as a number: `HighPart` is in the upper half.
 */
inline value class VulkanDeviceLuid(val value: ULong)
