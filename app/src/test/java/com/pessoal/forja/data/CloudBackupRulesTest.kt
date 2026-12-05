package com.pessoal.forja.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupRulesTest {

    @Test
    fun endpointDeveSerHttps() {
        assertEquals(
            "https://forja-backup.seu-usuario.workers.dev",
            CloudBackupRules.normalizeEndpoint(" https://forja-backup.seu-usuario.workers.dev/ ")
        )
        assertNull(CloudBackupRules.normalizeEndpoint("http://example.com"))
        assertNull(CloudBackupRules.normalizeEndpoint("example.com"))
    }

    @Test
    fun backupIdDeveSerValido() {
        assertTrue(CloudBackupRules.validBackupId("forja-pessoal"))
        assertFalse(CloudBackupRules.validBackupId("Forja Pessoal"))
        assertFalse(CloudBackupRules.validBackupId("ab"))
    }

    @Test
    fun validateDeveReportarProblemas() {
        assertNull(CloudBackupRules.validate("https://worker.test", "token", "forja-pessoal"))
        assertNotNull(CloudBackupRules.validate("http://worker.test", "token", "forja-pessoal"))
        assertNotNull(CloudBackupRules.validate("https://worker.test", "", "forja-pessoal"))
        assertNotNull(CloudBackupRules.validate("https://worker.test", "token", "ab"))
    }

    @Test
    fun hasConflictQuandoCloudTemVersaoDiferente() {
        val local = "abc"
        val remote = "def"
        val lastSync = "old"
        assertTrue(CloudBackupRules.hasConflict(remote, local, null))
        assertTrue(CloudBackupRules.hasConflict(remote, local, lastSync))
        assertFalse(CloudBackupRules.hasConflict(remote, remote, lastSync))
        assertFalse(CloudBackupRules.hasConflict(remote, local, remote))
    }

    @Test
    fun sha256DeveSerHexEstável() {
        val digest = CloudBackupRules.sha256("{\"version\":4}")
        assertEquals(64, digest.length)
        assertEquals(digest, CloudBackupRules.sha256("{\"version\":4}"))
    }
}
