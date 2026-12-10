/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.xml

import org.junit.jupiter.api.Test
import org.w3c.dom.Document
import sirius.kernel.health.HandledException
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests the [XMLGenerator] class.
 */
class XMLGeneratorTest {

    @Test
    fun `generate returns the XML written so far as UTF-8 string`() {
        val generator = XMLGenerator()
        generator.beginOutput("root")
        generator.property("umlaut", "äöü")
        generator.endOutput()

        val xml = generator.generate()

        assertTrue(xml.startsWith("""<?xml version="1.0" encoding="UTF-8"?>"""), xml)
        assertTrue(xml.contains("<umlaut>äöü</umlaut>"), xml)
        assertEquals(xml, generator.generate(StandardCharsets.UTF_8.name()))
        assertEquals(xml, generator.toString())
    }

    @Test
    fun `generate decodes the buffer with the given encoding`() {
        val generator = XMLGenerator()
        generator.beginOutput("root")
        generator.property("umlaut", "ä")
        generator.endOutput()

        // the buffer always holds UTF-8, so decoding it as Latin-1 turns the two bytes of the umlaut into two chars
        assertTrue(generator.generate(StandardCharsets.ISO_8859_1.name()).contains("<umlaut>Ã¤</umlaut>"))
    }

    @Test
    fun `generate reports an unknown encoding as handled exception`() {
        val generator = XMLGenerator()

        assertFailsWith<HandledException> { generator.generate("no-such-encoding") }
    }

    @Test
    fun `writeXML serializes a document including the XML declaration by default`() {
        val writer = StringWriter()

        XMLGenerator.writeXML(createSampleDocument(), writer, "UTF-8")

        val xml = writer.toString()
        assertTrue(xml.startsWith("<?xml"), xml)
        assertTrue(xml.contains("<child>x</child>"), xml)
    }

    @Test
    fun `writeXML can omit the XML declaration`() {
        val writer = StringWriter()

        XMLGenerator.writeXML(createSampleDocument(), writer, "UTF-8", true)

        val xml = writer.toString()
        assertFalse(xml.contains("<?xml"), xml)
        assertTrue(xml.trim().startsWith("<root>"), xml)
    }

    @Test
    fun `writeXML can serialize only the children of a node`() {
        val root = createSampleDocument().documentElement
        val outer = StringWriter()
        val inner = StringWriter()

        XMLGenerator.writeXML(root, outer, "UTF-8", true, true)
        XMLGenerator.writeXML(root, inner, "UTF-8", true, false)

        assertTrue(outer.toString().contains("<root>"), outer.toString())
        assertFalse(inner.toString().contains("root"), inner.toString())
        assertTrue(inner.toString().contains("<child>x</child>"), inner.toString())
        assertTrue(inner.toString().contains("<other/>"), inner.toString())
    }

    @Test
    fun `writeXML writes nothing for the children of an empty node`() {
        val writer = StringWriter()

        XMLGenerator.writeXML(createSampleDocument().createElement("empty"), writer, "UTF-8", true, false)

        assertEquals("", writer.toString())
    }

    @Test
    fun `createDocument creates a document with the given root element`() {
        val document = XMLGenerator.createDocument(null, "root", null)

        assertEquals("root", document.documentElement.nodeName)
        assertNull(document.documentElement.namespaceURI)
        assertNull(document.doctype)
    }

    @Test
    fun `createDocument binds the root element to the given namespace`() {
        val document = XMLGenerator.createDocument("urn:test", "t:root", null)

        assertEquals("urn:test", document.documentElement.namespaceURI)
        assertEquals("t", document.documentElement.prefix)
        assertEquals("root", document.documentElement.localName)
    }

    /**
     * Creates a document with a root element containing a child with text and an empty element.
     */
    private fun createSampleDocument(): Document {
        val document = XMLGenerator.createDocument(null, "root", null)
        val child = document.createElement("child")
        child.textContent = "x"
        document.documentElement.appendChild(child)
        document.documentElement.appendChild(document.createElement("other"))
        return document
    }
}
