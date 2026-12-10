/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.xml

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.xml.sax.SAXParseException
import sirius.kernel.SiriusExtension
import sirius.kernel.commons.ValueHolder
import sirius.kernel.health.Counter
import java.io.ByteArrayInputStream
import java.io.IOException
import java.text.ParseException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests the [XMLStructuredInput] class.
 */
internal class XMLStructuredInputTest {

    @Test
    fun `Read xml content with external DTD works`() {
        val input = XMLStructuredInput(
            ByteArrayInputStream(//language=xml
                """<?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE something_details SYSTEM "https://something.com/schemas/something/1.0.0/something.dtd">
                <something_details><something_number>123456</something_number></something_details>
                """.toByteArray()
            ), null
        )
        assertEquals("123456", input.root().queryString("."))
    }

    @Test
    fun `Preventing access to local resources works`() {
        val input = XMLStructuredInput(
            ByteArrayInputStream(//language=xml
                """<?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE root [<!ENTITY xxe SYSTEM "file:///etc/hosts">]>
                    <root>&xxe;</root>
                """.toByteArray()
            ), null
        )
        assertEquals(null, input.root().queryString("."))
    }

    @Test
    fun `getNode evaluates the xpath relative to the root element`() {
        val input = parse("<root><child><value>1</value></child></root>", null)

        assertEquals("1", input.getNode("child")?.queryString("value"))
        assertEquals(null, input.getNode("missing"))
    }

    @Test
    fun `toString serializes the root element`() {
        val input = parse("<root><child>1</child></root>", null)

        assertEquals("<root><child>1</child></root>", input.toString().replace(Regex("\\s"), ""))
    }

    @Test
    fun `setNewParent resets the input to a subtree`() {
        val input = parse("<root><child><value>1</value></child></root>", null)

        input.setNewParent(input.getNode("child")!!)

        assertEquals("child", input.root().nodeName)
        assertEquals("1", input.getNode("value")?.queryString("."))
    }

    @Test
    fun `a namespace context makes the parser namespace aware`() {
        val xml = """<t:root xmlns:t="urn:test"><t:child>1</t:child></t:root>"""

        assertEquals("urn:test", parse(xml, BasicNamespaceContext()).root().node.namespaceURI)
        assertEquals(null, parse(xml, null).root().node.namespaceURI)
    }

    @Test
    fun `malformed XML is reported as IOException`() {
        assertThrows<IOException> { parse("<root><unclosed></root>", null) }
    }

    /**
     * Parses the given XML string into an input.
     */
    private fun parse(xml: String, namespaceContext: BasicNamespaceContext?): XMLStructuredInput {
        return XMLStructuredInput(ByteArrayInputStream(xml.toByteArray()), namespaceContext)
    }

}
