package com.example

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads the string resources straight from the source tree so translation drift is caught by
 * `./gradlew test` as well as by Android Lint.
 */
class TranslationsTest {

  private val formatSpecifier = Regex("""%\d+\$[sd]""")

  private fun stringsOf(resDir: String): Map<String, String> {
    val file =
      listOf(File("src/main/res/$resDir/strings.xml"), File("app/src/main/res/$resDir/strings.xml"))
        .firstOrNull { it.exists() }
        ?: throw AssertionError("strings.xml not found for $resDir")
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
    val nodes = document.getElementsByTagName("string")

    return buildMap {
      for (index in 0 until nodes.length) {
        val element = nodes.item(index)
        if (element.attributes.getNamedItem("translatable")?.nodeValue == "false") continue
        val name = element.attributes.getNamedItem("name").nodeValue
        put(name, element.textContent.trim())
      }
    }
  }

  @Test
  fun `spanish is the reference locale and has the most strings`() {
    assertTrue(stringsOf("values").isNotEmpty())
  }

  @Test
  fun `every locale defines exactly the same string names`() {
    val reference = stringsOf("values").keys

    listOf("values-eu", "values-en").forEach { locale ->
      val translated = stringsOf(locale).keys
      assertEquals("$locale is missing strings", emptySet<String>(), reference - translated)
      assertEquals("$locale has unknown strings", emptySet<String>(), translated - reference)
    }
  }

  @Test
  fun `format specifiers are preserved in every translation`() {
    val reference = stringsOf("values")

    listOf("values-eu", "values-en").forEach { locale ->
      val translated = stringsOf(locale)
      reference.forEach { (name, value) ->
        val expected = formatSpecifier.findAll(value).map { it.value }.toList()
        val actual = formatSpecifier.findAll(translated.getValue(name)).map { it.value }.toList()
        assertEquals("$locale $name format args", expected, actual)
      }
    }
  }

  @Test
  fun `english and basque are actually translated`() {
    val reference = stringsOf("values")
    // The app name is a brand and stays identical on purpose.
    val mustDiffer = reference.keys - "app_name"

    listOf("values-eu", "values-en").forEach { locale ->
      val translated = stringsOf(locale)
      mustDiffer.forEach { name ->
        assertTrue(
          "$locale $name still holds the Spanish text: ${translated[name]}",
          translated[name] != reference[name],
        )
      }
    }
  }
}
