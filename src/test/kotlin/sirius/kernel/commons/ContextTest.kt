/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.commons

import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.Optional
import java.util.stream.Stream
import javax.script.ScriptContext
import javax.script.SimpleScriptContext
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Context] class.
 */
class ContextTest {

    @Test
    fun `a new context is empty`() {
        val context = Context.create()
        assertTrue(context.isEmpty())
        assertEquals(0, context.size)
        assertNull(context["unknown"])
        assertFalse(context.getValue("unknown").isFilled)
    }

    @Test
    fun `set stores values and supports chaining`() {
        val context = Context.create().set("a", 1).set("b", "test").set("c", null)
        assertEquals(3, context.size)
        assertEquals(1, context["a"])
        assertEquals("test", context.getValue("b").asString())
        assertTrue(context.containsKey("c"))
        assertNull(context["c"])
        assertTrue(context.containsValue("test"))
        assertFalse(context.containsValue("unknown"))
    }

    @Test
    fun `put stores the value like set`() {
        val context = Context.create()
        context["a"] = 1
        context["a"] = 2
        assertEquals(2, context["a"])
        assertEquals(1, context.size)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for set rejects Value and Optional")
    fun `set rejects Value and Optional`(store: (Context) -> Any?) {
        val context = Context.create()
        assertFailsWith<IllegalArgumentException> { store(context) }
        assertTrue(context.isEmpty())
    }

    @ParameterizedTest(name = "\"{0}\" limited to {1} is \"{2}\"")
    @MethodSource("generator for putLimited trims and truncates the string representation")
    fun `putLimited trims and truncates the string representation`(value: Any?, limit: Int, expected: String) {
        val context = Context.create()
        context.putLimited("a", value, limit)
        assertEquals(expected, context["a"])
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("generator for containsAllKeys checks every given key")
    fun `containsAllKeys checks every given key`(keys: List<String>, expected: Boolean) {
        val context = Context.create().set("a", 1).set("b", null)
        assertEquals(expected, context.containsAllKeys(keys))
    }

    @Test
    fun `remove and clear delete entries`() {
        val context = Context.create().set("a", 1).set("b", 2)
        assertEquals(1, context.remove("a"))
        assertNull(context.remove("unknown"))
        assertEquals(setOf("b"), context.keys)
        context.clear()
        assertTrue(context.isEmpty())
    }

    @Test
    fun `setAll and putAll copy all entries`() {
        val context = Context.create().setAll(mapOf("a" to 1, "b" to 2))
        context.putAll(mapOf("c" to 3))
        assertEquals<Map<String, Any?>>(mapOf("a" to 1, "b" to 2, "c" to 3), HashMap(context))
    }

    @Test
    fun `keys values and entries are sorted by key`() {
        val context = Context.create().set("c", 3).set("a", 1).set("b", 2)
        assertEquals(listOf("a", "b", "c"), context.keys.toList())
        assertEquals(listOf<Any?>(1, 2, 3), context.values.toList())
        assertEquals(listOf("a", "b", "c"), context.entries.map { it.key })
    }

    @Test
    fun `removeNulls drops only null values`() {
        val context = Context.create().set("a", null).set("b", "").set("c", 1)
        assertSame(context, context.removeNulls())
        assertEquals(listOf("b", "c"), context.keys.toList())
    }

    @Test
    fun `removeEmpty drops null and empty values`() {
        val context = Context.create().set("a", null).set("b", "").set("c", " ").set("d", 0)
        assertSame(context, context.removeEmpty())
        assertEquals(listOf("c", "d"), context.keys.toList())
    }

    @Test
    fun `completeWith only adds missing keys`() {
        val context = Context.create().set("a", 1)
        val other = Context.create().set("a", 2).set("b", 3)
        assertSame(context, context.completeWith(other))
        assertEquals(1, context["a"])
        assertEquals(3, context["b"])
        assertEquals(2, other["a"])
    }

    @Test
    fun `applyTo copies all entries into the engine scope`() {
        val scriptContext = SimpleScriptContext()
        Context.create().set("a", 1).set("b", "test").applyTo(scriptContext)
        assertEquals(1, scriptContext.getAttribute("a", ScriptContext.ENGINE_SCOPE))
        assertEquals("test", scriptContext.getAttribute("b", ScriptContext.ENGINE_SCOPE))
    }

    @Test
    fun `toString lists the contents`() {
        assertEquals("Context: [{a=1, b=2}]", Context.create().set("b", 2).set("a", 1).toString())
    }

    @Test
    fun `put returns the previously associated value like Map#put`() {
        val context = Context.create()
        assertNull(context.put("a", 1))
        assertEquals(1, context.put("a", 2))
        assertEquals(2, context["a"])
    }

    @Test
    fun `putIfAbsent returns null for a new key and keeps an existing value`() {
        val context = Context.create()
        assertNull(context.putIfAbsent("a", 1))
        assertEquals(1, context.putIfAbsent("a", 2))
        assertEquals(1, context["a"])
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for putAll and setAll reject Value and Optional like set")
    fun `putAll and setAll reject Value and Optional like set`(store: (Context) -> Any?) {
        val context = Context.create()
        assertFailsWith<IllegalArgumentException> { store(context) }
        assertTrue(context.isEmpty())
    }

    companion object {
        @JvmStatic
        private fun `generator for set rejects Value and Optional`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("set with a Value", { context: Context -> context.set("a", Value.of(1)) })),
                Arguments.of(named("set with an Optional", { context: Context -> context.set("a", Optional.of(1)) })),
                Arguments.of(named("put with a Value", { context: Context -> context["a"] = Value.of(1) }))
            )
        }

        @JvmStatic
        private fun `generator for putLimited trims and truncates the string representation`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("  abcdef  ", 3, "abc"),
                Arguments.of(12345, 10, "12345"),
                Arguments.of(null, 10, "")
            )
        }

        @JvmStatic
        private fun `generator for containsAllKeys checks every given key`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(listOf("a", "b"), true),
                Arguments.of(emptyList<String>(), true),
                Arguments.of(listOf("a", "c"), false)
            )
        }

        @JvmStatic
        private fun `generator for putAll and setAll reject Value and Optional like set`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(
                    named(
                        "putAll with a Value",
                        { context: Context -> context.putAll(mapOf("v" to Value.of(1))) })
                ),
                Arguments.of(
                    named(
                        "setAll with an Optional",
                        { context: Context -> context.setAll(mapOf("o" to Optional.of(1))) })
                )
            )
        }
    }
}
