package io.github.artcraftandroid.pdfcraft.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The text people read comes from res/values/strings.xml, so a translation covers all of it:
 * English written straight into a Text, a label or a message would stay English in every language.
 */
class UiTextTest {
    // a call or argument that shows its string, followed by a string with words in it
    private val shown = Regex(
        """\b(?:Text|tell|SheetRow|SheetTitle|BarIcon|ToolTile|QuickItem|OrganizeItem)\(\s*"([^"]*)"""" +
            """|\b(?:contentDescription|title|label|placeholder|confirm|dismiss|actionLabel|text)\s*=\s*"([^"]*)"""",
    )

    // file types and the letters drawn as icons are the same in every language
    private val sameEverywhere = setOf("PDF", "Ag")

    @Test
    fun noEnglishInTheCode() {
        val sources = File("src/main/java").walk().filter { it.extension == "kt" }.toList()
        assertTrue("no sources found", sources.isNotEmpty())
        val found = sources.flatMap { f ->
            f.readLines().withIndex().flatMap { (i, line) ->
                val comment = line.trimStart().let { it.startsWith("*") || it.startsWith("/*") }
                val code = if (comment) "" else line.substringBefore("// ")
                shown.findAll(code).mapNotNull { m ->
                    val s = m.groupValues[1].ifEmpty { m.groupValues[2] }
                    // words a person reads: a capital and lower case, or a space between letters
                    val words = Regex("""^[A-Z][a-z]|[A-Za-z] [A-Za-z]""").containsMatchIn(s)
                    if (words && s !in sameEverywhere) "${f.name}:${i + 1}: \"$s\"" else null
                }.toList()
            }
        }
        assertTrue("Text written in the code instead of res/values/strings.xml:\n" + found.joinToString("\n"), found.isEmpty())
    }
    @Test
    fun romanianStringsCoverEveryTranslatableEnglishString() {
        val english = readStringResources(File("src/main/res/values/strings.xml"))
        val romanian = readStringResources(File("src/main/res/values-ro/strings.xml"))
        val missing = english.keys - romanian.keys
        assertTrue(
            "Romanian strings missing: ${missing.sorted().joinToString()}",
            missing.isEmpty(),
        )
        val mismatched = english.keys.intersect(romanian.keys).filter { key ->
            placeholders(english.getValue(key)) != placeholders(romanian.getValue(key))
        }
        assertTrue(
            "Romanian placeholders differ: ${mismatched.sorted().joinToString()}",
            mismatched.isEmpty(),
        )
    }

    private fun readStringResources(file: File): Map<String, String> {
        require(file.isFile) { "Resource file not found: ${file.path}" }
        val pattern = Regex("""<string\s+name="([^"]+)"([^>]*)>([\s\S]*?)</string>""")
        return pattern.findAll(file.readText())
            .filterNot { it.groupValues[2].contains("""translatable="false"""") }
            .associate { it.groupValues[1] to it.groupValues[3] }
    }

    @Test
    fun romanianPluralsCoverEveryEnglishPluralAndKeepPlaceholders() {
        val english = readPluralResources(File("src/main/res/values/strings.xml"))
        val romanian = readPluralResources(File("src/main/res/values-ro/strings.xml"))
        val missing = english.keys - romanian.keys
        assertTrue(
            "Romanian plural resources missing: ${missing.sorted().joinToString()}",
            missing.isEmpty(),
        )
        val mismatched = english.keys.intersect(romanian.keys).flatMap { key ->
            val enItems = english.getValue(key)
            val roItems = romanian.getValue(key)
            enItems.keys.filter { quantity ->
                quantity !in roItems || placeholders(enItems.getValue(quantity)) != placeholders(roItems.getValue(quantity))
            }.map { quantity -> "$key:$quantity" }
        }
        assertTrue(
            "Romanian plural placeholders differ: ${mismatched.sorted().joinToString()}",
            mismatched.isEmpty(),
        )
    }

    private fun readPluralResources(file: File): Map<String, Map<String, String>> {
        val plurals = Regex("""<plurals\\s+name="([^"]+)"[^>]*>([\\s\\S]*?)</plurals>""")
        val items = Regex("""<item\\s+quantity="([^"]+)"[^>]*>([\\s\\S]*?)</item>""")
        return plurals.findAll(file.readText()).associate { plural ->
            val values = items.findAll(plural.groupValues[2]).associate {
                it.groupValues[1] to it.groupValues[2]
            }
            plural.groupValues[1] to values
        }
    }

    private fun placeholders(value: String): List<String> =
        Regex("""%(?:[0-9]+[$])?(?:\\.[0-9]+)?[a-z]""").findAll(value).map { it.value }.sorted().toList()

}
