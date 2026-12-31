package io.github.kotlinopenfoundation.vulkan.generator

/** The names of the parameters in generated calls of functions that Vulkan is called twice for. */
private const val COUNT = "count"
private const val ELEMENTS = "elements"

/** The handle that the constructor of a dispatchable handle needs in addition to its pointer. */
private val parentsOfHandles = mapOf(
  "VkCommandBuffer" to "device",
  "VkPhysicalDevice" to "instance",
  "VkQueue" to "device",
)

/** Maps the functions of Vulkan to those of the wrapper. */
internal class FunctionMapper(
  private val feature: VulkanFeature,
  private val members: StructMemberMapper,
  structs: List<VulkanStruct>,
) {

  private val structsByName = structs.associateBy { it.name }

  fun wrapperFunctionOf(function: VulkanFunction): WrapperFunction {
    val inputs = function.parameters.filter { isInput(it, function) }
    val output = function.parameters.singleOrNull { it.isWrittenByVulkan && !isCountOfOutput(it, function) }
    checkSupported(function, output)

    val call = FunctionCall(function, output)
    val body = when {
      output == null -> call.withoutOutput()
      output.length == null -> call.withSingleOutput(output)
      isCountedByVulkan(output, function) -> call.withEnumeration(output)
      else -> call.withListOutput(output)
    }
    return WrapperFunction(
      function,
      parameters = listOfNotNull(loaderParameter(function)) +
        inputs.map { inputParameter(it, function) } +
        listOfNotNull(output?.let(::keysParameter)),
      returnType = returnTypeOf(function, output),
      body = listOf(
        "val functions = ${tableOf(function)}",
        "val function = functions.${function.name} ?: functions.source.notAvailable(\"${function.name}\")",
      ) + body,
    )
  }

  private fun checkSupported(function: VulkanFunction, output: VulkanMember?) {
    val unsupported = function.parameters.filter { parameter ->
      val isKnownType = parameter.typeName == "char" || members.isSupportedType(parameter.typeName)
      val isOtherOutput =
        parameter.isWrittenByVulkan && parameter != output && !isCountOfOutput(parameter, function)
      isOtherOutput || (!isKnownType && !isAllocator(parameter))
    }
    check(unsupported.isEmpty()) {
      "The generator does not support the parameters ${unsupported.map { it.name }} of ${function.name}"
    }

    val isUnknownResult = function.returnType !in setOf("void", "VkResult") && function.returnType !in numberMappings
    check(!isUnknownResult) { "The generator does not support the result ${function.returnType} of ${function.name}" }
    check(output == null || function.returnType in setOf("void", "VkResult")) { "${function.name} has two results" }

    // the output would hide that e.g. a timeout was returned; enumerations handle their second code themselves
    val hidesResult = output != null && function.hasSeveralSuccessCodes && !isCountedByVulkan(output, function)
    check(!hidesResult) { "The generator cannot return the output of ${function.name} and ${function.successCodes}" }
  }

  private fun isAllocator(parameter: VulkanMember) = parameter.typeName == "VkAllocationCallbacks"

  /** Whether the parameter is one of the Kotlin function; the sizes of lists are not. */
  private fun isInput(parameter: VulkanMember, function: VulkanFunction): Boolean =
    !parameter.isWrittenByVulkan && !isAllocator(parameter) && function.parameters.none { it.length == parameter.name }

  private fun isCountOfOutput(parameter: VulkanMember, function: VulkanFunction): Boolean =
    parameter.isWrittenByVulkan && function.parameters.any { it.isWrittenByVulkan && it.length == parameter.name }

  private fun isCountedByVulkan(output: VulkanMember, function: VulkanFunction): Boolean =
    function.parameters.any { it.name == output.length && it.isWrittenByVulkan }

  private fun loaderParameter(function: VulkanFunction): FunctionParameter? =
    if (function.owner == VulkanFunctionOwner.Loader) FunctionParameter("loader", "VulkanLoader") else null

  private fun inputParameter(parameter: VulkanMember, function: VulkanFunction): FunctionParameter {
    val key = "${function.name}.${parameter.name}"
    val name = propertyName(parameter)
    if (isOwner(parameter, function)) {
      return FunctionParameter(name, "Vulkan${parameter.typeName.removePrefix("Vk")}Handle")
    }

    val mapping = members.elementMapping(parameter, key)
    // without its object, a call that destroys it would silently do nothing
    val isRequired =
      key in requiredMembers || function.name.startsWith("vkDestroy") || function.name.startsWith("vkFree")
    return when {
      isList(parameter, function) -> {
        val isOptional = parameter.isOptional || countOf(parameter, function).isOptional
        FunctionParameter(name, "List<${mapping.kotlinType}>", "emptyList()".takeIf { isOptional && !isRequired })
      }

      parameter.arraySize != null -> FunctionParameter(name, arrayClassOf(key))
      parameter.isPointer && parameter.isOptional -> FunctionParameter(name, "${mapping.kotlinType}?", "null")
      else -> FunctionParameter(name, mapping.kotlinType, mapping.zero.takeIf { parameter.isOptional && !isRequired })
    }
  }

  /** Whether the parameter is the handle that provides the function. */
  private fun isOwner(parameter: VulkanMember, function: VulkanFunction): Boolean =
    parameter == function.parameters.first() && function.owner != VulkanFunctionOwner.Loader

  private fun arrayClassOf(key: String): String =
    checkNotNull(arrayClasses[key]) { "The array $key needs a class in the rules of the generator" }

  private fun isList(parameter: VulkanMember, function: VulkanFunction): Boolean =
    function.parameters.any { it.name == parameter.length }

  private fun countOf(list: VulkanMember, function: VulkanFunction): VulkanMember =
    function.parameters.single { it.name == list.length }

  /** The parameter for the structs to query, or `null` if the [output] has no chain. */
  private fun keysParameter(output: VulkanMember): FunctionParameter? {
    val struct = extensibleStructOf(output) ?: return null
    return FunctionParameter("next", "VulkanChainKey<${struct.extensionInterface}>", isVararg = true)
  }

  private fun extensibleStructOf(output: VulkanMember): VulkanStruct? =
    structsByName[output.typeName]?.takeIf { it.chain?.isExtensible == true }

  private fun returnTypeOf(function: VulkanFunction, output: VulkanMember?): String? = when {
    output != null -> {
      val type = outputTypeOf(output, function)
      if (output.length == null) type else "List<$type>"
    }

    function.returnType == "void" -> null
    function.returnType == "VkResult" -> if (function.hasSeveralSuccessCodes) "VulkanResult" else null
    else -> numberMappings.getValue(function.returnType).kotlinType
  }

  private fun outputTypeOf(output: VulkanMember, function: VulkanFunction): String =
    if (output.typeName in parentsOfHandles) {
      "Vulkan${output.typeName.removePrefix("Vk")}Handle"
    } else {
      members.elementMapping(output, "${function.name}.${output.name}").kotlinType
    }

  private fun tableOf(function: VulkanFunction): String {
    val parameter = function.parameters.first()
    val handle = when {
      function.owner == VulkanFunctionOwner.Loader -> "loader"
      parameter.typeName == function.owner.cType -> parameter.name
      else -> "${parameter.name}.device"
    }
    return when (feature) {
      VulkanFeature.Core -> "$handle.functions"
      else -> "$handle.functionsOf(${function.owner.tableName(feature)})"
    }
  }

  /** Generates the statements that call the [function] and return its result. */
  private inner class FunctionCall(private val function: VulkanFunction, private val output: VulkanMember?) {

    private val lists = function.parameters.filter { !it.isWrittenByVulkan && isList(it, function) }

    /** The statements before the call: sizes of lists, and structs. */
    private val preparation = lists.flatMap(::sizeStatements) +
      function.parameters.filter { it != output && !it.isWrittenByVulkan }.flatMap(::variableStatements)

    private fun sizeStatements(list: VulkanMember): List<String> {
      val name = propertyName(list)
      // the size is read only once, so that a list changed meanwhile cannot cause a write beyond the memory
      val size = "val ${name}Size = $name.size"
      val firstList = lists.first { it.length == list.length }
      if (list == firstList) return listOf(size)

      val firstName = propertyName(firstList)
      val emptyAllowed = if (list.isOptional) "${name}Size == 0 || " else ""
      val message = "${function.name} got $${name}Size $name, but $${firstName}Size $firstName"
      return listOf(size, "require($emptyAllowed${name}Size == ${firstName}Size) { \"$message\" }")
    }

    private fun variableStatements(parameter: VulkanMember): List<String> {
      val name = propertyName(parameter)
      return when {
        parameter.arraySize != null -> {
          val mapping = members.elementMapping(parameter, "${function.name}.${parameter.name}")
          val array = nativeName(parameter)
          listOf("val $array = scratch.allocArray<${variableType(parameter)}>(${parameter.arraySize})") +
            List(parameter.arraySize.toInt()) { mapping.writeStatement("$array[$it]", "$name.component${it + 1}()") }
        }

        isStructPointer(parameter) -> listOf(
          "val ${nativeName(parameter)} = " +
            "scratch.writeVariable<${parameter.typeName}> { $name.writeTo(it, scratch) }",
        )

        else -> emptyList()
      }
    }

    private fun isStructPointer(parameter: VulkanMember): Boolean =
      parameter.isPointer && parameter.typeName != "char" && !isAllocator(parameter) && !isList(parameter, function)

    /** The arguments for all parameters, with those of [outputs] by the names of their parameters. */
    private fun call(outputs: Map<String, String> = emptyMap()): String {
      val arguments = function.parameters.map { outputs[it.name] ?: inputArgument(it) }
      return if (arguments.size <= 2) {
        "function(${arguments.joinToString()})"
      } else {
        "function(\n${arguments.joinToString("\n") { "  $it," }}\n)"
      }
    }

    private fun inputArgument(parameter: VulkanMember): String {
      val name = propertyName(parameter)
      val list = lists.firstOrNull { it.length == parameter.name }
      return when {
        isAllocator(parameter) -> "null"
        list != null -> "${propertyName(list)}Size.toUInt()"
        isOwner(parameter, function) -> "$name.nativePointer"
        isList(parameter, function) -> listArgument(parameter)
        parameter.typeName == "char" && parameter.isOptional -> "$name?.let { scratch.writeString(it) }"
        parameter.typeName == "char" -> "scratch.writeString($name)"
        parameter.arraySize != null || isStructPointer(parameter) -> nativeName(parameter)
        else -> members.elementMapping(parameter, "${function.name}.${parameter.name}").toNative(name)
      }
    }

    private fun listArgument(list: VulkanMember): String {
      val name = propertyName(list)
      val mapping = members.elementMapping(list, "${function.name}.${list.name}")
      val write = mapping.writeStatement(if (mapping.isStruct) "variable" else "variable.value", "value")
      return "scratch.writeList($name, ${name}Size) { value, variable -> $write }"
    }

    /** The statement that calls the function and throws if it returns an error. */
    private fun checkedCall(call: String): String =
      if (function.returnType == "VkResult") "checkResult(\"${function.name}\", $call)" else call

    fun withoutOutput(): List<String> {
      val statements = when {
        function.returnType != "VkResult" -> listOf(call())
        !function.hasSeveralSuccessCodes -> listOf(checkedCall(call()))
        else -> listOf("val result = ${call()}", "checkResult(\"${function.name}\", result)", "VulkanResult(result)")
      }
      return returning(preparation + statements)
    }

    fun withSingleOutput(output: VulkanMember): List<String> {
      val name = nativeName(output)
      val struct = structsByName[output.typeName]
      val checkedCall = checkedCall(call(mapOf(output.name to "$name.ptr")))
      // the first call returns the sizes of the lists in the chain
      val callForLists = if (struct?.chain?.isExtensible != true) null else {
        "if (scratch.allocateLists(next.asList(), $name.pNext)) {\n${checkedCall.indented()}\n}"
      }
      return returning(
        preparation +
          listOfNotNull(
            "val $name = scratch.alloc<${variableType(output)}>()",
            prepareStatement(name, struct),
            checkedCall,
            callForLists,
          ) +
          if (struct == null) readValue(output, "$name.value") else readStruct(name, struct),
      )
    }

    /** For a list whose size the parameters determine, e.g. `pAllocateInfo->commandBufferCount`. */
    fun withListOutput(output: VulkanMember): List<String> {
      val name = nativeName(output)
      val (parameterName, memberName) = checkNotNull(output.length).split("->").also {
        check(it.size == 2) { "The generator does not support the length ${output.length} in ${function.name}" }
      }
      val parameter = function.parameters.single { it.name == parameterName }
      val size = "${name}Size"
      return returning(
        preparation + listOf(
          "val $size = ${nativeName(parameter)}.pointed.$memberName",
          "val $name = scratch.allocateList<${variableType(output)}>($size)",
          checkedCall(call(mapOf(output.name to name))),
          "$name.readList($size) { array, index -> ${readValue(output, "array[index]")} }",
        ),
      )
    }

    /** For a list whose size Vulkan returns in a first call. */
    fun withEnumeration(output: VulkanMember): List<String> {
      val struct = structsByName[output.typeName]
      val call = call(mapOf(checkNotNull(output.length) to COUNT, output.name to ELEMENTS))
      val result = if (function.returnType == "VkResult") "" else "\n    VK_SUCCESS"
      val prepare = prepareStatement("element", struct)?.let { "\n  prepare = { element, scratch -> $it }," }.orEmpty()
      val read = if (struct == null) readValue(output, "it.value") else readStruct("it", struct)

      val statement = """
        |enumerate<${variableType(output)}, _>(
        |  "${function.name}",
        |  call = { $COUNT, $ELEMENTS ->
        |${call.indented().indented()}$result
        |  },$prepare
        |  read = { $read },
        |)""".trimMargin()
      return returning(preparation + statement)
    }

    /** Returns `null` for outputs that need no preparation. */
    private fun prepareStatement(name: String, struct: VulkanStruct?): String? = when {
      struct?.chain == null -> null
      struct.chain.isExtensible -> "$name.prepareForReading(scratch, next.asList())"
      else -> "$name.prepareForReading(scratch)"
    }

    private fun readStruct(name: String, struct: VulkanStruct): String =
      if (struct.chain?.isExtensible == true) "$name.read(next.asList())" else "$name.read()"

    private fun readValue(output: VulkanMember, value: String): String {
      val parent = parentsOfHandles[output.typeName]
      if (parent != null) {
        val message = "${function.name} returned no ${propertyName(output)}"
        return "${outputTypeOf(output, function)}(checkNotNull($value) { \"$message\" }, $parent)"
      }
      val mapping = members.elementMapping(output, "${function.name}.${output.name}")
      val read = checkNotNull(mapping.fromNative) { "The generator cannot read ${output.name} of ${function.name}" }
      return read(value)
    }

    /**
     * Returns the value of the last statement, with the scratch buffer around the statements if they need it.
     * If the check missed a use of the buffer, the generated source would not compile.
     */
    private fun returning(statements: List<String>): List<String> {
      val returned = if (returnTypeOf(function, output) == null) "" else "return "
      if (statements.none { "scratch." in it || ", scratch)" in it }) {
        return statements.dropLast(1) + "$returned${statements.last()}"
      }
      return listOf("${returned}withScratchBuffer { scratch ->\n${statements.joinToString("\n").indented()}\n}")
    }

    private fun nativeName(parameter: VulkanMember): String =
      "native" + propertyName(parameter).replaceFirstChar(Char::uppercase)
  }

  /** The type of a C variable for the value behind a pointer. */
  private fun variableType(parameter: VulkanMember): String = when (val typeName = parameter.typeName) {
    in structsByName -> typeName
    "float" -> "FloatVar"
    "uint32_t" -> "UIntVar"
    "uint64_t" -> "ULongVar"
    else -> "${typeName}Var"
  }
}

private val VulkanFunction.hasSeveralSuccessCodes: Boolean get() = successCodes.size > 1
