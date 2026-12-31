@file:OptIn(ExperimentalForeignApi::class, ExperimentalAtomicApi::class, VulkanNativeInterop::class)

package io.github.kotlinopenfoundation.vulkan.wrapper.handles

import io.github.kotlinopenfoundation.vulkan.cinterop.VkInstance
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanModuleApi
import io.github.kotlinopenfoundation.vulkan.wrapper.VulkanNativeInterop
import kotlinx.cinterop.ExperimentalForeignApi
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * What the wrapper has to keep as long as Vulkan can use it, such as the callbacks for debug messages.
 *
 * It belongs to the Vulkan instance and not to a handle, as an application can create several handles of an instance.
 */
@VulkanModuleApi
object VulkanInstanceResources {

  // changes are rare, so each one replaces the map
  private val resourcesByOwner = AtomicReference(emptyMap<Owner, List<AutoCloseable>>())

  /**
   * Keeps the [resources] until the [owner] is removed: the [instance] itself, or an object that belongs to it.
   * They must not throw when they are closed, as others would stay open.
   */
  fun add(instance: VulkanInstanceHandle, owner: VulkanObject, resources: List<AutoCloseable>) {
    if (resources.isEmpty()) return

    val key = Owner(instance.nativePointer, owner)
    change { it + (key to it[key].orEmpty() + resources) }
  }

  /**
   * Returns the resources of the [owner], for the instance itself also those of all its objects.
   *
   * It has to be called before the [owner] is destroyed, as another thread could then create one with the same address.
   * The caller has to close the resources afterwards, as Vulkan can still use them until then.
   */
  fun remove(instance: VulkanInstanceHandle, owner: VulkanObject): List<AutoCloseable> {
    val isInstance = owner == instance
    val isRemoved = { key: Owner -> key.instance == instance.nativePointer && (isInstance || key.owner == owner) }
    val previous = change { resources -> resources.filterKeys { !isRemoved(it) } }
    return previous.filterKeys(isRemoved).values.flatten()
  }

  /** Returns the previous value. */
  private inline fun change(
    transform: (Map<Owner, List<AutoCloseable>>) -> Map<Owner, List<AutoCloseable>>,
  ): Map<Owner, List<AutoCloseable>> {
    while (true) {
      val current = resourcesByOwner.load()
      if (resourcesByOwner.compareAndSet(current, transform(current))) return current
    }
  }

  private data class Owner(val instance: VkInstance, val owner: VulkanObject)
}
