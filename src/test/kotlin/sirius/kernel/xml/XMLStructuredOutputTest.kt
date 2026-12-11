/*
 * Made with all the love in the world
 * by scireum in Stuttgart, Germany
 *
 * Copyright by scireum GmbH
 * https://www.scireum.de - info@scireum.de
 */

package sirius.kernel.xml

import org.junit.jupiter.api.Named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import sirius.kernel.commons.Amount
import sirius.kernel.commons.NumberFormat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests the [XMLStructuredOutput] class along with the bookkeeping of [AbstractStructuredOutput].
 */
class XMLStructuredOutputTest {

    @Test
    fun `objects, arrays and properties end up as nested elements`() {
        val root = render { output ->
            output.beginResult("root")
            output.property("name", "Test")
            output.beginObject("child")
            output.property("name", "Child")
            output.endObject()
            output.beginArray("items")
            output.beginObject("item")
            output.property("pos", 1)
            output.endObject()
            output.beginObject("item")
            output.property("pos", 2)
            output.endObject()
            output.endArray()
            output.endResult()
        }

        assertEquals("root", root.nodeName)
        assertEquals("Test", root.queryString("name"))
        assertEquals("Child", root.queryString("child/name"))
        assertEquals(listOf("1", "2"), root.queryNodeList("items/item/pos").map { it.queryString(".") })
    }

    @Test
    fun `beginResult without a name uses result as root element`() {
        val generator = XMLGenerator()
        generator.beginResult()
        generator.endResult()

        assertTrue(generator.generate().contains("<result/>"), generator.generate())
    }

    @Test
    fun `property values are escaped and strings are not trimmed`() {
        val root = render { output ->
            output.beginOutput("root")
            output.property("text", " <a & b> ")
            output.endOutput()
        }

        assertEquals(" <a & b> ", root.queryRawString("text"))
    }

    @ParameterizedTest(name = "{0} is written as {1}")
    @MethodSource("generator for property values use machine formats and full ISO date times")
    fun `property values use machine formats and full ISO date times`(value: Any, expected: String) {
        val root = render { output ->
            output.beginOutput("root")
            output.property("value", value)
            output.endOutput()
        }

        assertEquals(expected, root.queryString("value"))
    }

    @Test
    fun `null properties become empty elements unless they are only written if filled`() {
        val root = render { output ->
            output.beginOutput("root")
            output.property("nothing", null)
            output.nullsafeProperty("nullsafe", null)
            output.propertyIfFilled("skipped", null)
            output.propertyIfFilled("kept", "")
            output.endOutput()
        }

        assertTrue(root.queryNode("nothing") != null, "a null property is written")
        assertEquals("", root.queryRawString("nothing"))
        assertEquals("", root.queryRawString("nullsafe"))
        assertNull(root.queryNode("skipped"), "a null property is left out")
        assertTrue(root.queryNode("kept") != null, "an empty string is a value and is written")
    }

    @Test
    fun `properties with attributes carry the attributes`() {
        val root = render { output ->
            output.beginOutput("root")
            output.property("plain", "x", Attribute.set("id", 1))
            output.propertyIfFilled("filled", "y", Attribute.set("id", 2))
            output.propertyIfFilled("skipped", null, Attribute.set("id", 3))
            output.nullsafeProperty("nullsafe", null, Attribute.set("id", 4))
            output.endOutput()
        }

        assertEquals("x", root.queryString("plain[@id='1']"))
        assertEquals("y", root.queryString("filled[@id='2']"))
        assertNull(root.queryNode("skipped"))
        assertEquals("4", root.queryString("nullsafe/@id"))
        assertEquals("", root.queryRawString("nullsafe"))
    }

    @Test
    fun `objects and the root element can be built with attributes`() {
        val generator = XMLGenerator()
        generator.buildBegin("root").addAttribute("version", "1").addAttribute("xmlns", "t", "urn:test").build()
        generator.buildObject("child").addAttribute("id", "c1").build()
        generator.endObject()
        generator.beginObject("other", Attribute.set("id", "o1"), Attribute.set("t", "kind", "special"))
        generator.endObject()
        generator.endOutput()

        val xml = generator.generate()
        assertTrue(xml.contains("""<root version="1" xmlns:t="urn:test">"""), xml)
        assertTrue(xml.contains("""<child id="c1"/>"""), xml)
        assertTrue(xml.contains("""<other id="o1" t:kind="special"/>"""), xml)
    }

    @Test
    fun `namespaced variants prefix the element names`() {
        val generator = XMLGenerator()
        generator.beginNamespacedOutput("t", "root", Attribute.set("xmlns", "t", "urn:test"))
        generator.namespacedProperty("t", "plain", "x", Attribute.set("id", 1))
        generator.namespacedPropertyIfFilled("t", "filled", "y")
        generator.namespacedPropertyIfFilled("t", "skipped", null)
        generator.nullsafeProperty("t", "nullsafe", null as Any?)
        generator.beginNamespacedObject("t", "object")
        generator.endObject()
        generator.beginNamespacedArray("t", "array")
        generator.endArray()
        generator.endOutput()

        val xml = generator.generate()
        assertTrue(xml.contains("""<t:root xmlns:t="urn:test">"""), xml)
        assertTrue(xml.contains("""<t:plain id="1">x</t:plain>"""), xml)
        assertTrue(xml.contains("<t:filled>y</t:filled>"), xml)
        assertFalse(xml.contains("t:skipped"), xml)
        assertTrue(xml.contains("<t:nullsafe/>"), xml)
        assertTrue(xml.contains("<t:object/>"), xml)
        assertTrue(xml.contains("<t:array/>"), xml)
        assertTrue(xml.trim().endsWith("</t:root>"), xml)
    }

    @Test
    fun `beginNamespacedResult prefixes the root element`() {
        val generator = XMLGenerator()
        generator.beginNamespacedResult("t", "root")
        generator.endResult()

        assertTrue(generator.generate().contains("<t:root/>"), generator.generate())
    }

    @Test
    fun `cdataProperty wraps the data in a CDATA section`() {
        val generator = XMLGenerator()
        generator.beginOutput("root")
        generator.cdataProperty("html", "<b>bold</b>", Attribute.set("type", "html"))
        generator.endOutput()

        val xml = generator.generate()
        assertTrue(xml.contains("""<html type="html"><![CDATA[<b>bold</b>]]></html>"""), xml)
        assertEquals("<b>bold</b>", parse(xml).queryString("html"))
    }

    @Test
    fun `text adds character data to the current element and ignores null`() {
        val root = render { output ->
            output.beginOutput("root")
            output.beginObject("mixed")
            output.text("value ")
            output.text(null)
            output.text(42)
            output.endObject()
            output.endOutput()
        }

        assertEquals("value 42", root.queryString("mixed"))
    }

    @Test
    fun `arrays can be generated from collections`() {
        val root = render { output ->
            output.beginOutput("root")
            output.array("plain", "item", listOf(1, 2))
            output.array("mapped", listOf("a", "b")) { out, element -> out.property("entry", element.uppercase()) }
            output.endOutput()
        }

        assertEquals(listOf("1", "2"), root.queryNodeList("plain/item").map { it.queryString(".") })
        assertEquals(listOf("A", "B"), root.queryNodeList("mapped/entry").map { it.queryString(".") })
    }

    @Test
    fun `records are written as objects with one property per component`() {
        val root = render { output ->
            output.beginOutput("root")
            output.`object`("point", Point(1, "first"))
            output.property("nested", Point(2, null))
            output.`object`("missing", null)
            output.endOutput()
        }

        assertEquals("1", root.queryString("point/x"))
        assertEquals("first", root.queryString("point/label"))
        assertEquals("2", root.queryString("nested/x"))
        assertEquals("", root.queryRawString("nested/label"))
        assertNull(root.queryNode("missing"))
    }

    @ParameterizedTest(name = "{0} with smart rounding {1} is written as \"{2}\"")
    @MethodSource("generator for amounts are formatted with the given number format")
    fun `amounts are formatted with the given number format`(amount: Amount?, smartRound: Boolean, expected: String) {
        val root = render { output ->
            output.beginOutput("root")
            output.amountProperty("amount", amount, NumberFormat.MACHINE_TWO_DECIMAL_PLACES, smartRound)
            output.endOutput()
        }

        assertEquals(expected, root.queryRawString("amount"))
    }

    @Test
    fun `isCurrentObjectEmpty tracks whether the current element received content`() {
        val generator = XMLGenerator()
        assertTrue(generator.isCurrentObjectEmpty)

        generator.beginOutput("root")
        assertTrue(generator.isCurrentObjectEmpty)
        generator.beginObject("child")
        assertTrue(generator.isCurrentObjectEmpty)
        generator.property("name", "x")
        assertFalse(generator.isCurrentObjectEmpty)
        generator.endObject()
        assertFalse(generator.isCurrentObjectEmpty, "the root now contains the child")
        generator.beginArray("array")
        assertTrue(generator.isCurrentObjectEmpty)
        generator.endArray()
        generator.endOutput()
    }

    @Test
    fun `nested outputs only finish the document when the outermost one is ended`() {
        val generator = XMLGenerator()
        generator.beginOutput("outer")
        generator.beginOutput("inner")
        generator.endOutput()
        generator.property("after", 1)
        generator.endOutput()

        val root = parse(generator.generate())
        assertEquals("outer", root.nodeName)
        assertTrue(root.queryNode("inner") != null)
        assertEquals("1", root.queryString("after"))
    }

    @Test
    fun `ending the output closes the underlying stream`() {
        val stream = CloseTrackingStream()
        val output = XMLStructuredOutput(stream)
        output.beginOutput("root")
        assertFalse(stream.closed)

        output.endOutput()

        assertTrue(stream.closed)
    }

    @Test
    fun `close closes the underlying stream`() {
        val stream = CloseTrackingStream()

        XMLStructuredOutput(stream).close()

        assertTrue(stream.closed)
    }

    @Test
    fun `the encoding and doc type are written into the XML header`() {
        val stream = ByteArrayOutputStream()
        val output = XMLStructuredOutput(stream, StandardCharsets.ISO_8859_1, "test.dtd")
        output.beginOutput("root")
        output.property("umlaut", "ä")
        output.endOutput()

        val xml = stream.toString(StandardCharsets.ISO_8859_1)
        assertTrue(xml.startsWith("""<?xml version="1.0" encoding="ISO-8859-1"?>"""), xml)
        assertTrue(xml.contains("""<!DOCTYPE root SYSTEM "test.dtd">"""), xml)
        assertTrue(stream.toByteArray().contains(0xE4.toByte()), "the umlaut is written as a single Latin-1 byte")
    }

    @Test
    fun `the doc type can be given without an encoding`() {
        val stream = ByteArrayOutputStream()
        val output = XMLStructuredOutput(stream, "test.dtd")
        output.beginOutput("root")
        output.endOutput()

        assertTrue(stream.toString(StandardCharsets.UTF_8).contains("""<!DOCTYPE root SYSTEM "test.dtd">"""))
    }

    @Test
    fun `properties cannot be placed outside of an object or array`() {
        val generator = XMLGenerator()

        assertFailsWith<IllegalArgumentException> { generator.property("name", "x") }
        assertFailsWith<IllegalArgumentException> {
            generator.amountProperty("name", Amount.ONE, NumberFormat.MACHINE_TWO_DECIMAL_PLACES, false)
        }
    }

    @ParameterizedTest(name = "{1} while {0}")
    @MethodSource("generator for closing an element which is not open is rejected")
    fun `closing an element which is not open is rejected`(
        setup: (XMLGenerator) -> Unit,
        close: (XMLGenerator) -> Unit
    ) {
        val generator = XMLGenerator()
        setup(generator)

        assertFailsWith<IllegalArgumentException> { close(generator) }
    }

    @Test
    fun `a rejected close leaves the generator usable`() {
        val generator = XMLGenerator()
        assertFailsWith<IllegalArgumentException> { generator.endObject() }

        generator.beginOutput("root")
        generator.endOutput()

        assertTrue(generator.generate().contains("<root/>"), generator.generate())
    }

    @Test
    fun `ending the output while elements are still open is rejected`() {
        val generator = XMLGenerator()
        generator.beginOutput("root")
        generator.beginObject("open")

        assertFailsWith<IllegalArgumentException> { generator.endOutput() }
    }

    @Test
    fun `null attribute values are written as empty attributes`() {
        val generator = XMLGenerator()
        generator.buildBegin("root")
            .addAttribute("xmlns", "t", "urn:test")
            .addAttribute("version", null)
            .addAttribute("t", "kind", null)
            .build()
        generator.beginObject("other", Attribute.set("id", null))
        generator.endObject()
        generator.endOutput()

        val xml = generator.generate()
        assertTrue(xml.contains("""<root xmlns:t="urn:test" version="" t:kind="">"""), xml)
        assertTrue(xml.contains("""<other id=""/>"""), xml)
    }

    /**
     * Runs the given producer against a fresh [XMLGenerator] and parses the result.
     *
     * @param producer the code writing the XML, including beginning and ending the output
     * @return the root element of the generated XML
     */
    private fun render(producer: (XMLGenerator) -> Unit): StructuredNode {
        val generator = XMLGenerator()
        producer(generator)
        return parse(generator.generate())
    }

    private fun parse(xml: String): StructuredNode {
        return XMLStructuredInput(ByteArrayInputStream(xml.toByteArray()), null).root()
    }

    /**
     * Represents a record which is serialized component by component.
     */
    @JvmRecord
    data class Point(val x: Int, val label: String?)

    /**
     * Remembers whether the stream was closed.
     */
    private class CloseTrackingStream : ByteArrayOutputStream() {
        var closed = false

        override fun close() {
            closed = true
            super.close()
        }
    }

    companion object {
        @JvmStatic
        private fun `generator for property values use machine formats and full ISO date times`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(42, "42"),
                Arguments.of(1.5, "1.5"),
                Arguments.of(true, "true"),
                Arguments.of(LocalDate.of(2024, 3, 15), "2024-03-15"),
                Arguments.of(LocalDateTime.of(2024, 3, 15, 10, 15, 30), "2024-03-15T10:15:30")
            )
        }

        @JvmStatic
        private fun `generator for amounts are formatted with the given number format`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(Amount.of(1234.5), false, "1234.50"),
                Arguments.of(Amount.of(1234), true, "1234"),
                Arguments.of(Amount.NOTHING, false, ""),
                Arguments.of(null, false, "")
            )
        }

        @JvmStatic
        private fun `generator for closing an element which is not open is rejected`(): Stream<Arguments> {
            val nothingOpen = Named.of<(XMLGenerator) -> Unit>("nothing is open") {}
            val rootOpen = Named.of<(XMLGenerator) -> Unit>("the root is open") { it.beginOutput("root") }
            val arrayOpen = Named.of<(XMLGenerator) -> Unit>("an array is open") {
                it.beginOutput("root")
                it.beginArray("array")
            }
            val endObject = Named.of<(XMLGenerator) -> Unit>("endObject") { it.endObject() }
            val endArray = Named.of<(XMLGenerator) -> Unit>("endArray") { it.endArray() }

            return Stream.of(
                Arguments.of(nothingOpen, endObject),
                Arguments.of(nothingOpen, endArray),
                Arguments.of(rootOpen, endArray),
                Arguments.of(arrayOpen, endObject)
            )
        }
    }
}
