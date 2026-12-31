package io.github.kotlinopenfoundation.vulkan.generator

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class ConstantRulesTest {

  private val names = handWrittenConstants + hiddenConstants

  @Test
  fun `a constant without a rule is rejected`() {
    checkForUnknownConstants(names)

    val failure = assertFailsWith<IllegalStateException> { checkForUnknownConstants(names + "VK_NEW_LIMIT") }
    assertContains(failure.message.orEmpty(), "[VK_NEW_LIMIT]")
  }

  @Test
  fun `a rule for a constant that Vulkan does not have is rejected`() {
    checkConstantRules(names)

    listOf("VK_WHOLE_SIZE", "VK_UUID_SIZE").forEach { name ->
      val failure = assertFailsWith<IllegalStateException> { checkConstantRules(names - name) }
      assertContains(failure.message.orEmpty(), "[$name]")
    }
  }
}
