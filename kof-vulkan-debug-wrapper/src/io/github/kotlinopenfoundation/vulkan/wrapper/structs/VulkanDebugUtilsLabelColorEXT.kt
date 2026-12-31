package io.github.kotlinopenfoundation.vulkan.wrapper.structs

/**
 * The color in which tools can show a label, with components from 0 to 1; an array of four numbers in Vulkan.
 *
 * @param red The first number.
 * @param green The second number.
 * @param blue The third number.
 * @param alpha The fourth number.
 */
data class VulkanDebugUtilsLabelColorEXT(val red: Float, val green: Float, val blue: Float, val alpha: Float) {

  companion object {

    /** Tools choose the color. */
    val Unspecified: VulkanDebugUtilsLabelColorEXT = VulkanDebugUtilsLabelColorEXT(0f, 0f, 0f, 0f)
  }
}
