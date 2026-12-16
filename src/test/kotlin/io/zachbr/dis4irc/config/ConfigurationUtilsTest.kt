/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.config

import io.zachbr.dis4irc.bridge.IrcClientCertConfiguration
import io.zachbr.dis4irc.bridge.IrcSaslConfiguration
import io.zachbr.dis4irc.bridge.pier.irc.certificateFingerprint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.spongepowered.configurate.CommentedConfigurationNode
import java.nio.file.Path

class ConfigurationUtilsTest {
    private fun bridgeNode(): CommentedConfigurationNode {
        val bridge = CommentedConfigurationNode.root().node("bridges", "default")
        bridge.makeDefaultNode()
        bridge.node("discord-api-key").set("test-token")
        return bridge
    }

    @Test
    fun testIgnoredNicksAreNormalizedAndScopedToIrc() {
        val bridge = bridgeNode()
        bridge.node("join-quit-ignore-nicks").setList(String::class.java, listOf("WrongScope"))
        bridge.node("irc", "join-quit-ignore-nicks")
            .setList(String::class.java, listOf(" SomeBot ", "SOMEBOT", "", "  ", "Regular"))

        assertEquals(setOf("somebot", "regular"), bridge.toBridgeConfiguration().irc.joinQuitIgnoreNicks)
    }

    @Test
    fun testSaslIsOffByDefault() {
        assertNull(bridgeNode().toBridgeConfiguration().irc.sasl)

        val emptySasl = bridgeNode()
        emptySasl.node("irc", "sasl").set(emptyMap<String, String>())
        assertNull(emptySasl.toBridgeConfiguration().irc.sasl)
    }

    @Test
    fun testSaslCredentials() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "account").set("account")
        bridge.node("irc", "sasl", "password").set("secret")

        val irc = bridge.toBridgeConfiguration().irc
        assertEquals(IrcSaslConfiguration.Plain("account", "secret"), irc.sasl)
        assertFalse(irc.toString().contains("secret"))
        assertFalse(irc.toLoggable().contains("secret"))
    }

    @Test
    fun testSaslRequiresAccountAndPassword() {
        val accountOnly = bridgeNode()
        accountOnly.node("irc", "sasl", "account").set("account")
        assertThrows(IllegalArgumentException::class.java) { accountOnly.toBridgeConfiguration() }

        val passwordOnly = bridgeNode()
        passwordOnly.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { passwordOnly.toBridgeConfiguration() }

        val misspelled = bridgeNode()
        misspelled.node("irc", "sasl", "acount").set("account")
        misspelled.node("irc", "sasl", "pasword").set("secret")
        assertThrows(IllegalArgumentException::class.java) { misspelled.toBridgeConfiguration() }

        val notABlock = bridgeNode()
        notABlock.node("irc", "sasl").set(true)
        assertThrows(IllegalArgumentException::class.java) { notABlock.toBridgeConfiguration() }
    }

    @Test
    fun testPasswordsWithoutSsl() {
        // SASL is new, so it can require the opt-in
        val sasl = bridgeNode()
        sasl.node("irc", "use-ssl").set(false)
        sasl.node("irc", "sasl", "account").set("account")
        sasl.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { sasl.toBridgeConfiguration() }
        sasl.node("irc", "allow-passwords-without-ssl").set(true)
        assertEquals(IrcSaslConfiguration.Plain("account", "secret"), sasl.toBridgeConfiguration().irc.sasl)

        // irc.password only gets a warning, so that existing configs keep working
        val pass = bridgeNode()
        pass.node("irc", "use-ssl").set(false)
        pass.node("irc", "password").set("secret")
        assertEquals("secret", pass.toBridgeConfiguration().irc.password)
    }

    @Test
    fun testExplicitPlainMechanism() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "mechanism").set("plain")
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }

        bridge.node("irc", "sasl", "account").set("account")
        bridge.node("irc", "sasl", "password").set("secret")
        assertEquals(IrcSaslConfiguration.Plain("account", "secret"), bridge.toBridgeConfiguration().irc.sasl)
    }

    @Test
    fun testUnknownSaslMechanism() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "mechanism").set("SCRAM-SHA-256")
        bridge.node("irc", "sasl", "account").set("account")
        bridge.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testClientCertIsOffByDefault() {
        assertNull(bridgeNode().toBridgeConfiguration().irc.clientCert)
    }

    @Test
    fun testSaslExternal() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "mechanism").set("EXTERNAL")
        bridge.node("irc", "client-cert-file").set(testFile("ec.crt").toString())
        bridge.node("irc", "client-key-file").set(testFile("ec.key").toString())

        val irc = bridge.toBridgeConfiguration().irc
        assertEquals(IrcSaslConfiguration.External, irc.sasl)
        assertEquals(IrcClientCertConfiguration(testFile("ec.crt"), testFile("ec.key"), null), irc.clientCert)
    }

    @Test
    fun testClientCertWithoutSasl() {
        val bridge = bridgeNode()
        bridge.node("irc", "client-cert-file").set(testFile("rsa.crt").toString())
        bridge.node("irc", "client-key-file").set(testFile("rsa.key").toString())

        val irc = bridge.toBridgeConfiguration().irc
        assertNull(irc.sasl)
        assertEquals(testFile("rsa.crt"), irc.clientCert?.certFile)
    }

    @Test
    fun testClientKeyDefaultsToCertFile() {
        val bridge = bridgeNode()
        bridge.node("irc", "client-cert-file").set(testFile("ec-combined.pem").toString())

        val cert = bridge.toBridgeConfiguration().irc.clientCert
        assertEquals(IrcClientCertConfiguration(testFile("ec-combined.pem"), testFile("ec-combined.pem"), null), cert)
    }

    @Test
    fun testEncryptedClientKey() {
        val bridge = bridgeNode()
        bridge.node("irc", "client-cert-file").set(testFile("ec.crt").toString())
        bridge.node("irc", "client-key-file").set(testFile("ec-encrypted.key").toString())
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }

        bridge.node("irc", "client-key-password").set("wrong")
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }

        bridge.node("irc", "client-key-password").set("test-password")
        val irc = bridge.toBridgeConfiguration().irc
        assertEquals("test-password", irc.clientCert?.keyPassword)
        assertFalse(irc.toString().contains("test-password"))
        assertFalse(irc.toLoggable().contains("test-password"))
    }

    @Test
    fun testClientCertRequiresSsl() {
        val bridge = bridgeNode()
        bridge.node("irc", "use-ssl").set(false)
        bridge.node("irc", "client-cert-file").set(testFile("ec-combined.pem").toString())
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testClientKeyRequiresCert() {
        val bridge = bridgeNode()
        bridge.node("irc", "client-key-file").set(testFile("ec.key").toString())
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testMissingClientCertFile() {
        val bridge = bridgeNode()
        bridge.node("irc", "client-cert-file").set(testFile("ec.crt").resolveSibling("missing.crt").toString())
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testSaslExternalRequiresClientCert() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "mechanism").set("EXTERNAL")
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testSaslExternalRejectsPassword() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "mechanism").set("EXTERNAL")
        bridge.node("irc", "client-cert-file").set(testFile("ec-combined.pem").toString())
        bridge.node("irc", "sasl", "account").set("account")
        bridge.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { bridge.toBridgeConfiguration() }
    }

    @Test
    fun testClientCertificateCheck() {
        fun check(cert: String, key: String, password: String? = null) =
            checkClientCertificate(IrcClientCertConfiguration(testFile(cert), testFile(key), password))

        assertNull(check("ec.crt", "ec.key"))
        assertNull(check("rsa.crt", "rsa.key"))
        assertNull(check("ec-combined.pem", "ec-combined.pem"))
        assertNull(check("ec.crt", "ec-encrypted.key", "test-password"))

        // the IRC library's TLS code (Netty 4.1 without BouncyCastle) can't load these keys
        assertProblem("Ed25519 keys are not", check("ed25519.crt", "ed25519.key"))
        assertProblem("openssl pkcs8 -topk8", check("ec.crt", "ec-sec1.key"))
        assertProblem("set client-key-password", check("ec.crt", "ec-encrypted.key"))
        assertProblem("Check client-key-password", check("ec.crt", "ec-encrypted.key", "wrong"))
        assertNotNull(check("ec.key", "ec.key")) // no certificate
    }

    @Test
    fun testCertificateFingerprint() {
        // openssl x509 -in ec.crt -noout -fingerprint -sha512
        val expected = "cdaa08b1e3fd9b8735646eb7d45cad46b2f889c67fb32eafb5b39afc41f5757e" +
                "8dc30cbe79f87c48e8dfa4294a22481ec86d5c8ef15ac782cd3b987871bbdc41"
        assertEquals(expected, certificateFingerprint(testFile("ec.crt")))
        assertEquals(expected, certificateFingerprint(testFile("ec-combined.pem")))
        assertNull(certificateFingerprint(testFile("ec.key")))
    }

    private fun assertProblem(expected: String, problem: String?) {
        assertTrue(problem?.contains(expected) == true, "expected '$expected' in: $problem")
    }

    private fun testFile(name: String): Path = Path.of(javaClass.getResource("/client-certs/$name")!!.toURI())
}
