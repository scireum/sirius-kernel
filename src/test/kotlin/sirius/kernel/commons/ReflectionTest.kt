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
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.NullAndEmptySource
import java.io.Serializable
import java.util.Locale
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [Reflection] class.
 */
class ReflectionTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', nullValues = ["null"], textBlock = """
        null | null
        ''   | ''
        a    | A
        abc  | Abc
        ABC  | ABC
        1abc | 1abc"""
    )
    fun `toFirstUpper capitalizes the first character only`(input: String?, expected: String?) {
        assertEquals(expected, Reflection.toFirstUpper(input))
    }

    @Test
    fun `getter prefers a get-method`() {
        assertEquals("getName", Reflection.getter(Child::class.java, "name").name)
    }

    @Test
    fun `getter falls back to an is-method`() {
        assertEquals("isActive", Reflection.getter(Child::class.java, "active").name)
    }

    @Test
    fun `getter falls back to a method named like the property`() {
        assertEquals("size", Reflection.getter(Child::class.java, "size").name)
    }

    @Test
    fun `getter finds inherited methods`() {
        assertEquals("getId", Reflection.getter(Child::class.java, "id").name)
    }

    @Test
    fun `getter reports a missing property`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            Reflection.getter(Child::class.java, "unknown")
        }
        assertTrue(exception.message!!.contains("unknown"))
        assertTrue(exception.cause is NoSuchMethodException)
    }

    @Test
    fun `setter finds a set-method with the given parameter type`() {
        val setter = Reflection.setter(Child::class.java, "name", String::class.java)
        assertEquals("setName", setter.name)

        val child = Child()
        setter.invoke(child, "Test")
        assertEquals("Test", child.name)
    }

    @ParameterizedTest(name = "{0} of type {1}")
    @MethodSource("generator for setter reports a missing or mistyped property")
    fun `setter reports a missing or mistyped property`(property: String, type: Class<*>) {
        val exception = assertFailsWith<IllegalArgumentException> {
            Reflection.setter(Child::class.java, property, type)
        }
        assertTrue(exception.message!!.contains(property))
    }

    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @NullAndEmptySource
    fun `evalAccessPath returns the root for an empty path`(path: String?) {
        val child = Child()
        assertSame(child, Reflection.evalAccessPath(path, child))
    }

    @Test
    fun `evalAccessPath returns null for a null root`() {
        assertNull(Reflection.evalAccessPath("name", null))
    }

    @ParameterizedTest(name = "{0} is {1}")
    @MethodSource("generator for evalAccessPath follows a dotted path of getters")
    fun `evalAccessPath follows a dotted path of getters`(path: String, expected: Any) {
        val child = Child()
        child.name = "Inner"
        val parent = Child()
        parent.child = child

        assertEquals(expected, Reflection.evalAccessPath(path, parent))
    }

    @Test
    fun `evalAccessPath stops at a null intermediate value`() {
        assertNull(Reflection.evalAccessPath("child.name", Child()))
    }

    @Test
    fun `evalAccessPath wraps exceptions thrown by a getter`() {
        val exception = assertFailsWith<IllegalArgumentException> {
            Reflection.evalAccessPath("broken", Child())
        }
        assertTrue(exception.message!!.contains("getBroken"))
        assertTrue(exception.message!!.contains("Broken on purpose"))
    }

    @Test
    fun `evalAccessPath reports an unknown property`() {
        assertFailsWith<IllegalArgumentException> {
            Reflection.evalAccessPath("unknown", Child())
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for walkHierarchy visits the class and its superclasses but not Object")
    fun `walkHierarchy visits the class and its superclasses but not Object`(
        type: Class<*>,
        expected: List<Class<*>>
    ) {
        val visited = mutableListOf<Class<*>>()
        Reflection.walkHierarchy(type) { visited.add(it) }
        assertEquals(expected, visited)
    }

    @Test
    fun `walkHierarchy visits only the interface itself for an interface`() {
        val visited = mutableListOf<Class<*>>()
        Reflection.walkHierarchy(Serializable::class.java) { visited.add(it) }
        assertEquals<List<Class<*>>>(listOf(Serializable::class.java), visited)
    }

    @Test
    fun `walkHierarchy propagates exceptions of the handler`() {
        assertFailsWith<IllegalStateException> {
            Reflection.walkHierarchy(Child::class.java) { throw IllegalStateException("Stop") }
        }
    }

    @Test
    fun `getAllFields includes private fields of all superclasses`() {
        val fieldNames = Reflection.getAllFields(Child::class.java).map { it.name }
        assertTrue(fieldNames.containsAll(listOf("name", "child", "id")))
        assertTrue(Reflection.getAllFields(Any::class.java).isEmpty())
    }

    @ParameterizedTest(name = "{1} is a subclass of {0}: {2}")
    @MethodSource("generator for isSubclassOf checks assignability")
    fun `isSubclassOf checks assignability`(type: Class<*>, subclass: Class<*>, expected: Boolean) {
        assertEquals(expected, Reflection.isSubclassOf(type, subclass))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        i  | I
        id | Id"""
    )
    fun `toFirstUpper does not depend on the default locale`(input: String, expected: String) {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals(expected, Reflection.toFirstUpper(input))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `getter does not depend on the default locale`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals("getId", Reflection.getter(Child::class.java, "id").name)
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    /**
     * Provides an inherited property to check that superclasses are considered.
     */
    open class Parent {
        private val id = 42L

        fun getId() = id
    }

    /**
     * Provides properties accessible via get-, is- and plain methods as well as a getter which always fails.
     */
    class Child : Parent() {
        var name: String? = null
        var child: Child? = null
        val isActive = true

        fun size() = 1

        fun getBroken(): String = throw IllegalStateException("Broken on purpose")
    }

    companion object {
        @JvmStatic
        private fun `generator for setter reports a missing or mistyped property`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("unknown", named("String", String::class.java)),
                Arguments.of("name", named("int", Int::class.java))
            )
        }

        @JvmStatic
        private fun `generator for evalAccessPath follows a dotted path of getters`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("child.name", "Inner"),
                Arguments.of("child.active", true),
                Arguments.of("child.id", 42L)
            )
        }

        @JvmStatic
        private fun `generator for walkHierarchy visits the class and its superclasses but not Object`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("Child", Child::class.java), listOf(Child::class.java, Parent::class.java)),
                Arguments.of(named("Object", Any::class.java), emptyList<Class<*>>())
            )
        }

        @JvmStatic
        private fun `generator for isSubclassOf checks assignability`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(named("Parent", Parent::class.java), named("Child", Child::class.java), true),
                Arguments.of(named("Parent", Parent::class.java), named("Parent", Parent::class.java), true),
                Arguments.of(named("Object", Any::class.java), named("Child", Child::class.java), true),
                Arguments.of(named("Child", Child::class.java), named("Parent", Parent::class.java), false)
            )
        }
    }
}
