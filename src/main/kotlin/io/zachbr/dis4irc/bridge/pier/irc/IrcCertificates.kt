/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.bridge.pier.irc

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64

private val PEM_CERTIFICATE = Regex("-----BEGIN CERTIFICATE-----([A-Za-z0-9+/=\\s]+)-----END CERTIFICATE-----")

/**
 * Returns the SHA-512 fingerprint of the first certificate in a PEM file, in the form networks like
 * Libera.Chat use for CertFP (e.g. NickServ CERT ADD), or null if the file has no readable certificate.
 */
fun certificateFingerprint(certFile: Path): String? {
    return try {
        val base64 = PEM_CERTIFICATE.find(Files.readString(certFile))?.groupValues?.get(1) ?: return null
        val der = Base64.getMimeDecoder().decode(base64)
        MessageDigest.getInstance("SHA-512").digest(der).joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }
}
