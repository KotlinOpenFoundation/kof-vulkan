package io.github.kotlinopenfoundation.vulkan.wrapper.structs

import kotlin.uuid.Uuid

/** Identifies the layout of images with optimal tiling, so that their data can be copied between devices. */
inline value class VulkanOptimalTilingLayoutUuid(val value: Uuid)
