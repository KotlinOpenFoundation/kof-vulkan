@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.memory

import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.native.concurrent.ThreadLocal

// alone in its file, as using any other property of the file would allocate the buffer of the thread
@VulkanModuleApi
@PublishedApi
@ThreadLocal
internal val threadScratchBuffer = ScratchBuffer()
