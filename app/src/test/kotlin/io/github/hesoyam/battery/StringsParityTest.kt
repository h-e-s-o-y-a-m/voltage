package io.github.hesoyam.battery

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** English and Russian resources must define the same keys with the same format arguments. */
class StringsParityTest {
    private fun load(path: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val n = nodes.item(i)
            n.attributes.getNamedItem("name").nodeValue to n.textContent
        }
    }

    private val args = Regex("%(\\d+)\\$[sd]")

    @Test fun ruMatchesEn() {
        val en = load("src/main/res/values/strings.xml")
        val ru = load("src/main/res/values-ru/strings.xml")
        assertThat(en).isNotEmpty()
        assertThat(ru.keys).containsExactlyElementsIn(en.keys)
        en.forEach { (k, v) ->
            assertWithMessage(k).that(args.findAll(ru.getValue(k)).map { it.value }.toSet()).isEqualTo(args.findAll(v).map { it.value }.toSet())
        }
    }
}
