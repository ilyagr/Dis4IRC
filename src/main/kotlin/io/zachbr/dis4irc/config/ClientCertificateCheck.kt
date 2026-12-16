/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.config

import io.netty.handler.ssl.SslContextBuilder
import io.zachbr.dis4irc.bridge.IrcClientCertConfiguration
import java.nio.file.Files

/**
 * Checks that the IRC library will be able to load the client certificate and key.
 *
 * The IRC library only reads these files when it connects and then just reports Netty's exception,
 * so check at startup instead, where the common mistakes can be explained.
 *
 * @return a description of the problem, or null if the certificate and key load
 */
fun checkClientCertificate(cert: IrcClientCertConfiguration): String? {
    for ((name, file) in listOf("client-cert-file" to cert.certFile, "client-key-file" to cert.keyFile)) {
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            return "IRC $name $file does not exist or is not readable"
        }
    }

    try {
        // the same call the IRC library makes when connecting with TLS
        SslContextBuilder.forClient()
            .keyManager(cert.certFile.toFile(), cert.keyFile.toFile(), cert.keyPassword)
            .build()
    } catch (e: Exception) {
        return "Cannot load IRC client certificate ${cert.certFile} with key ${cert.keyFile}: " +
                "${describeCause(e)}${keyHint(cert)}"
    }
    return null
}

private fun describeCause(e: Exception): String {
    // the outermost message from Netty only repeats the file name, the next one says what went wrong
    val messages = generateSequence<Throwable>(e) { it.cause }.mapNotNull { it.message }.toList()
    return messages.getOrNull(1) ?: messages.firstOrNull() ?: e.toString()
}

private fun keyHint(cert: IrcClientCertConfiguration): String {
    val key = try {
        Files.readString(cert.keyFile)
    } catch (e: Exception) {
        return ""
    }

    return when {
        key.contains("-----BEGIN RSA PRIVATE KEY-----") || key.contains("-----BEGIN EC PRIVATE KEY-----") ->
            ". The key must be in PKCS #8 format (BEGIN PRIVATE KEY). Convert it with: " +
                    "openssl pkcs8 -topk8 -nocrypt -in OLD.key -out NEW.key"
        key.contains("-----BEGIN OPENSSH PRIVATE KEY-----") ->
            ". OpenSSH keys are not supported, the key must be a PEM file in PKCS #8 format (BEGIN PRIVATE KEY)"
        key.contains("-----BEGIN ENCRYPTED PRIVATE KEY-----") && cert.keyPassword == null ->
            ". The key is encrypted, set client-key-password"
        key.contains("-----BEGIN ENCRYPTED PRIVATE KEY-----") ->
            ". Check client-key-password"
        key.contains("-----BEGIN PRIVATE KEY-----") ->
            ". Only RSA and ECDSA keys are supported, Ed25519 keys are not"
        else -> ""
    }
}
