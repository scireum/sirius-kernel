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
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.Text
import java.io.ByteArrayInputStream
import java.util.stream.Stream
import javax.xml.namespace.NamespaceContext
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the [StructuredNode] class.
 */
class StructuredNodeTest {

    @Test
    fun `of wraps the given node`() {
        val root = parse(SAMPLE)
        val node = StructuredNode.of(root.node)

        assertSame(root.node, node.node)
        assertEquals("root", node.nodeName)
        assertEquals("1", node.queryString("item[1]/@id"))
    }

    @Test
    fun `is and as check and cast the type of the underlying node`() {
        val root = parse(SAMPLE)

        assertTrue(root.`is`(Element::class.java))
        assertFalse(root.`is`(Text::class.java))
        assertEquals("root", root.`as`(Element::class.java).tagName)
    }

    @Test
    fun `getChildren includes text nodes`() {
        val node = parse("<root>text<a/><b/></root>")

        assertEquals(listOf("#text", "a", "b"), node.children.map { it.nodeName })
        assertEquals(emptyList(), node.queryNode("a")!!.children)
    }

    @Test
    fun `attributes can be read as a map or one by one`() {
        val item = parse(SAMPLE).queryNode("item[1]")!!

        assertEquals(mapOf("id" to "1", "kind" to "first"), item.attributes)
        assertEquals("first", item.getAttribute("kind").asString())
        assertTrue(item.getAttribute("missing").isNull)
    }

    @Test
    fun `nodes without attributes yield no attributes`() {
        val text = parse("<root>text</root>").children.first()

        assertEquals(emptyMap(), text.attributes)
        assertTrue(text.getAttribute("id").isNull)
    }

    @Test
    fun `queryNode returns the first match or null`() {
        val root = parse(SAMPLE)

        assertEquals("1", root.queryNode("item")!!.getAttribute("id").asString())
        assertNull(root.queryNode("missing"))
    }

    @Test
    fun `queryNodeList keeps the nodes attached to the document unless cloning is requested`() {
        val root = parse(SAMPLE)

        val attached = root.queryNodeList("item")
        val cloned = root.queryNodeList("item", true)

        assertEquals(listOf("1", "2"), attached.map { it.getAttribute("id").asString() })
        assertEquals(listOf("1", "2"), cloned.map { it.getAttribute("id").asString() })
        assertEquals("root", attached.first().node.parentNode.nodeName)
        assertNull(cloned.first().node.parentNode)
        assertEquals(emptyList(), root.queryNodeList("missing"))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for raw queries keep whitespace while the other queries trim")
    fun `raw queries keep whitespace while the other queries trim`(
        query: (StructuredNode, String) -> String?,
        expected: String
    ) {
        assertEquals(expected, query(parse(SAMPLE), "text"))
    }

    @Test
    fun `queries for missing nodes yield null or empty values`() {
        val root = parse(SAMPLE)

        assertNull(root.queryRawString("missing"))
        assertNull(root.queryString("missing"))
        assertTrue(root.queryValue("missing").isNull)
        assertTrue(root.queryRawValue("missing").isNull)
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
        text    | true
        empty   | false
        missing | false"""
    )
    fun `isFilled and isEmpty check for non-blank content`(path: String, filled: Boolean) {
        val root = parse(SAMPLE)

        assertEquals(filled, root.isFilled(path))
        assertEquals(!filled, root.isEmpty(path))
    }

    @Test
    fun `queryXMLString serializes the matching node with or without its outer element`() {
        val root = parse("<root><b><c>1</c></b></root>")

        assertEquals("<b><c>1</c></b>", root.queryXMLString("b")!!.withoutWhitespace())
        assertEquals("<c>1</c>", root.queryInnerXMLString("b")!!.withoutWhitespace())
        assertNull(root.queryXMLString("missing"))
        assertNull(root.queryInnerXMLString("missing"))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("generator for invalid xpath expressions are reported as illegal arguments")
    fun `invalid xpath expressions are reported as illegal arguments`(query: (StructuredNode, String) -> Any?) {
        val root = parse(SAMPLE)

        assertFailsWith<IllegalArgumentException> { query(root, "[") }
    }

    @Test
    fun `queries resolve prefixes using the given namespace context`() {
        val context = BasicNamespaceContext().withNamespace("t", "urn:test")
        val root = parse("""<root xmlns:x="urn:test"><x:item>value</x:item></root>""", context)

        assertEquals("value", root.queryString("t:item"))
        assertEquals("x:item", root.queryNode("t:item")!!.nodeName)
        assertEquals(1, root.queryNodeList("t:item").size)
        assertEquals("value", root.children.first().queryString("."), "children keep the namespace context")
    }

    @Test
    fun `visitNodes visits all elements in document order`() {
        val names = mutableListOf<String>()

        parse("<root>a<b>b<c/></b></root>").visitNodes { names.add(it.nodeName) }

        assertEquals(listOf("root", "b", "c"), names)
    }

    @Test
    fun `visitTexts visits all text nodes in document order`() {
        val texts = mutableListOf<String>()

        parse("<root>a<b>b<c>c</c></b><!--comment--></root>").visitTexts { texts.add(it.nodeValue) }

        assertEquals(listOf("a", "b", "c"), texts)
    }

    @Test
    fun `visit invokes both handlers and skips other node types`() {
        val visited = mutableListOf<String>()

        parse("<root>a<?pi data?><b/></root>").visit({ visited.add(it.nodeName) }, { visited.add(it.nodeValue) })

        assertEquals(listOf("root", "a", "b"), visited)
    }

    @Test
    fun `toString serializes the node without XML declaration`() {
        val root = parse("<root><a>1</a></root>")

        assertEquals("<root><a>1</a></root>", root.toString().withoutWhitespace())
        assertEquals("<a>1</a>", root.queryNode("a").toString().withoutWhitespace())
    }

    @Test
    fun `getNode returns the wrapped node`() {
        val root = parse(SAMPLE)

        assertEquals(Node.ELEMENT_NODE, root.node.nodeType)
    }

    @Test
    fun `queryXMLString resolves prefixes using the given namespace context`() {
        val context = BasicNamespaceContext().withNamespace("t", "urn:test")
        val root = parse("""<root xmlns:x="urn:test"><x:item><x:inner>value</x:inner></x:item></root>""", context)

        assertEquals(
            """<x:itemxmlns:x="urn:test"><x:inner>value</x:inner></x:item>""",
            root.queryXMLString("t:item")?.withoutWhitespace()
        )
        assertEquals(
            """<x:innerxmlns:x="urn:test">value</x:inner>""",
            root.queryInnerXMLString("t:item")?.withoutWhitespace()
        )
    }

    /**
     * Parses the given XML and returns its root element.
     *
     * @param xml              the XML to parse
     * @param namespaceContext the namespace context to resolve prefixes in queries, which also makes the parser
     *                         namespace aware
     * @return the root element wrapped as structured node
     */
    private fun parse(xml: String, namespaceContext: NamespaceContext? = null): StructuredNode {
        return XMLStructuredInput(ByteArrayInputStream(xml.toByteArray()), namespaceContext).root()
    }

    /**
     * Removes all whitespace, so that serialized XML can be compared regardless of its indentation.
     */
    private fun String.withoutWhitespace() = replace(Regex("\\s"), "")

    companion object {
        @JvmStatic
        private fun `generator for raw queries keep whitespace while the other queries trim`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(query("queryRawString") { node, path -> node.queryRawString(path) }, "  padded  "),
                Arguments.of(query("queryString") { node, path -> node.queryString(path) }, "padded"),
                Arguments.of(query("queryRawValue") { node, path -> node.queryRawValue(path).rawString }, "  padded  "),
                Arguments.of(query("queryValue") { node, path -> node.queryValue(path).rawString }, "padded")
            )
        }

        @JvmStatic
        private fun `generator for invalid xpath expressions are reported as illegal arguments`(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(query("queryNode") { node, path -> node.queryNode(path) }),
                Arguments.of(query("queryNodeList") { node, path -> node.queryNodeList(path) }),
                Arguments.of(query("queryRawString") { node, path -> node.queryRawString(path) }),
                Arguments.of(query("queryXMLString") { node, path -> node.queryXMLString(path) })
            )
        }

        /**
         * Names the given query after the method it calls, so that the test report shows which one was run.
         */
        private fun <T> query(
            name: String,
            query: (StructuredNode, String) -> T
        ): Named<(StructuredNode, String) -> T> {
            return Named.of(name, query)
        }

        /**
         * A document with repeated elements, attributes, padded and blank texts.
         */
        private const val SAMPLE = """<root>
            <item id="1" kind="first"/>
            <item id="2"/>
            <text>  padded  </text>
            <empty>   </empty>
        </root>"""
    }
}
