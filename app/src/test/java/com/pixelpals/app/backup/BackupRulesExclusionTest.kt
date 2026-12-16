package com.pixelpals.app.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * M14: las reglas de backup/D2D excluyen todo el contenido privado de la app
 * (root, file, database, sharedpref, external y sus variantes device_*), de modo
 * que ni tokens de compra, ni prefs, ni la base Room viajen en cloud-backup ni en
 * device-transfer. `allowBackup=false` se mantiene en el manifiesto.
 */
class BackupRulesExclusionTest {

    private val expectedDomains: Set<String> = setOf(
        "root",
        "file",
        "database",
        "sharedpref",
        "external",
        "device_root",
        "device_file",
        "device_database",
        "device_sharedpref",
    )

    @Test
    fun dataExtractionRulesExcludeAllDomainsFromCloudBackupAndDeviceTransfer() {
        val root: Element = parse("res/xml/data_extraction_rules.xml").documentElement
        assertEquals("data-extraction-rules", root.tagName)
        for (section: String in listOf("cloud-backup", "device-transfer")) {
            val sections = root.getElementsByTagName(section)
            assertEquals("$section debe aparecer exactamente una vez", 1, sections.length)
            assertExcludesAllDomains(section, sections.item(0) as Element)
        }
    }

    @Test
    fun legacyBackupRulesExcludeAllDomains() {
        val root: Element = parse("res/xml/backup_rules.xml").documentElement
        assertEquals("full-backup-content", root.tagName)
        assertExcludesAllDomains("full-backup-content", root)
    }

    @Test
    fun manifestKeepsBackupDisabledAndPointsToBothRuleFiles() {
        val manifest: String = locate("AndroidManifest.xml").readText()
        assertTrue(
            "allowBackup=false debe mantenerse en el manifiesto",
            manifest.contains("android:allowBackup=\"false\""),
        )
        assertTrue(
            "dataExtractionRules debe apuntar a las reglas de Android 12+",
            manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""),
        )
        assertTrue(
            "fullBackupContent debe apuntar a las reglas de Android 11 y anteriores",
            manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""),
        )
    }

    private fun assertExcludesAllDomains(sectionName: String, section: Element) {
        val excludeNodes = section.getElementsByTagName("exclude")
        val excludedDomains: Set<String> = (0 until excludeNodes.length).map { index: Int ->
            val exclude: Element = excludeNodes.item(index) as Element
            assertEquals(
                "$sectionName: cada exclusión debe cubrir el dominio completo",
                ".",
                exclude.getAttribute("path"),
            )
            exclude.getAttribute("domain")
        }.toSet()
        assertEquals(
            "$sectionName debe excluir explícitamente todos los dominios privados",
            expectedDomains,
            excludedDomains,
        )
        assertEquals(
            "$sectionName no debe declarar ningún include",
            0,
            section.getElementsByTagName("include").length,
        )
    }

    private fun parse(relativePath: String): Document {
        val factory: DocumentBuilderFactory = DocumentBuilderFactory.newInstance()
        return factory.newDocumentBuilder().parse(locate(relativePath))
    }

    private fun locate(relativePath: String): File {
        val candidates: List<File> = listOf(
            File("src/main/$relativePath"),
            File("app/src/main/$relativePath"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Recurso no encontrado: $relativePath (cwd=${File(".").absolutePath})")
    }
}
