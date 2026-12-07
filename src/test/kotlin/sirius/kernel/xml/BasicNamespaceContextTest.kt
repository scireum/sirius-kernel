/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.xml

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Tests the [BasicNamespaceContext] class.
 */
class BasicNamespaceContextTest {

    @ParameterizedTest(name = "prefix {0} resolves to {1}")
    @CsvSource(
        delimiter = '|', textBlock = """
        a | urn:a
        b | urn:b
        c |"""
    )
    fun `registered prefixes resolve to their namespace URI`(prefix: String, expectedUri: String?) {
        val context = BasicNamespaceContext().withNamespace("a", "urn:a").withNamespace("b", "urn:b")

        assertEquals(expectedUri, context.getNamespaceURI(prefix))
    }

    @Test
    fun `registering a prefix again replaces its namespace URI`() {
        val context = BasicNamespaceContext().withNamespace("a", "urn:old").withNamespace("a", "urn:new")

        assertEquals("urn:new", context.getNamespaceURI("a"))
        assertNull(context.getPrefix("urn:old"))
    }

    @Test
    fun `namespace URIs resolve to their prefixes`() {
        val context = BasicNamespaceContext()
            .withNamespace("a", "urn:a")
            .withNamespace("other", "urn:shared")
            .withNamespace("alias", "urn:shared")

        assertEquals("a", context.getPrefix("urn:a"))
        assertNull(context.getPrefix("urn:unknown"))
        assertEquals(setOf("other", "alias"), context.getPrefixes("urn:shared").asSequence().toSet())
        assertFalse(context.getPrefixes("urn:unknown").hasNext())
    }

    @Test
    fun `getPrefixAndUris lists all registrations`() {
        val context = BasicNamespaceContext().withNamespace("a", "urn:a").withNamespace("b", "urn:b")

        assertEquals(
            mapOf("a" to "urn:a", "b" to "urn:b"),
            context.prefixAndUris.toList().associate { it.key to it.value })
    }
}
