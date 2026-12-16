/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.bridge

import org.spongepowered.configurate.CommentedConfigurationNode
import java.nio.file.Path
import java.util.regex.Pattern

val MATCH_ALL_INDIV = Regex(".")
/**
 * Main bridge configuration data class
 */
data class BridgeConfiguration(
    val bridgeName: String,
    val announceJoinsQuits: Boolean,
    val announceExtras: Boolean,
    val channelMappings: List<ChannelMapping>,
    val irc: IrcConfiguration,
    val discord: DiscordConfiguration,
    val rawNode: CommentedConfigurationNode
) {
    /** toString with no sensitive info */
    fun toLoggable(): String {
        return "BridgeConfiguration(" +
                "bridgeName='$bridgeName', " +
                "announceJoinsQuits=$announceJoinsQuits, " +
                "announceExtras=$announceExtras, " +
                "channelMappings=$channelMappings, " +
                irc.toLoggable() + " " +
                discord.toLoggable() + " " +
                "rawNode=(hash) ${rawNode.hashCode()})"
    }
}

data class IrcConfiguration (
    val hostname: String,
    val password: String?,
    val port: Int,
    val sslEnabled: Boolean,
    val allowInvalidCerts: Boolean,
    val nickName: String,
    val userName: String,
    val realName: String,
    val antiPing: Boolean,
    val useNickNameColor: Boolean,
    val noPrefixRegex: Pattern?,
    val announceForwardedCommands: Boolean,
    val discordReplyContextLimit: Int,
    val startupRawCommands: List<String>,
    val sendDiscordEmbeds: Boolean,
    /** Lowercased IRC nicks whose join/part/quit/kick messages are not announced */
    val joinQuitIgnoreNicks: Set<String>,
    /** How to authenticate with SASL, or null if the config has no sasl block */
    val sasl: IrcSaslConfiguration?,
    /** TLS client certificate to present to the server, or null to not present one */
    val clientCert: IrcClientCertConfiguration?
) {
    fun toLoggable(): String {
        return "IrcConfiguration(" +
                "hostname='$hostname', " +
                "password=${password?.replace(MATCH_ALL_INDIV, "*")}, " +
                "port=$port, " +
                "sslEnabled=$sslEnabled, " +
                "allowInvalidCerts=$allowInvalidCerts, " +
                "nickName='$nickName', " +
                "userName='$userName', " +
                "realName='$realName', " +
                "antiPing=$antiPing, " +
                "useNickNameColor=$useNickNameColor, " +
                "noPrefixRegex=$noPrefixRegex, " +
                "announceForwardedCommands=$announceForwardedCommands, " +
                "discordReplyContextLimit=$discordReplyContextLimit, " +
                "startupRawCommands=$startupRawCommands" +
                "sendDiscordEmbeds=$sendDiscordEmbeds, " +
                "joinQuitIgnoreNicks=$joinQuitIgnoreNicks, " +
                "sasl=$sasl, " +
                "clientCert=$clientCert" +
                ")"
    }
}

sealed interface IrcSaslConfiguration {
    /** Name of the SASL mechanism, as the server lists it */
    val mechanism: String

    /** SASL PLAIN: log in with an account name and password */
    data class Plain(
        val account: String,
        val password: String
    ) : IrcSaslConfiguration {
        override val mechanism get() = "PLAIN"

        /** toString with no sensitive info, also used by IrcConfiguration's generated toString */
        override fun toString(): String {
            return "Plain(account='$account', password=${password.replace(MATCH_ALL_INDIV, "*")})"
        }
    }

    /** SASL EXTERNAL: the server identifies the account by the TLS client certificate */
    data object External : IrcSaslConfiguration {
        override val mechanism get() = "EXTERNAL"
    }
}

data class IrcClientCertConfiguration(
    /** PEM file with the certificate, optionally followed by its chain */
    val certFile: Path,
    /** PEM file with the PKCS #8 private key; may be the same file as [certFile] */
    val keyFile: Path,
    /** Password for an encrypted private key, or null if the key is not encrypted */
    val keyPassword: String?
) {
    /** toString with no sensitive info, also used by IrcConfiguration's generated toString */
    override fun toString(): String {
        return "IrcClientCertConfiguration(certFile=$certFile, keyFile=$keyFile, " +
                "keyPassword=${keyPassword?.replace(MATCH_ALL_INDIV, "*")})"
    }
}

data class DiscordConfiguration(
    val apiKey: String,
    val webHooks: List<WebhookMapping>,
    val activityType: String,
    val activityDesc: String,
    val activityUrl: String,
    val onlineStatus: String,
    val suppressUrlPreview: Boolean
) {
    fun toLoggable(): String {
        return "DiscordConfiguration(" +
                "apiKey='${apiKey.replace(MATCH_ALL_INDIV, "*")}', " +
                "webHooks=${webHooks.map { it.toLoggable() }}, " +
                "activityType=${activityType}, " +
                "activityDesc=${activityDesc}, " +
                "activityUrl=${activityUrl}, " +
                "onlineStatus=${onlineStatus}" +
                "suppressUrlPreview=${suppressUrlPreview}" +
                ")"
    }
}

/**
 * Simple channel-to-channel configuration data class
 */
data class ChannelMapping(
    val discordChannel: String,
    val ircChannel: String
)

/**
 * Simple discord-to-webhook configuration data class
 */
data class WebhookMapping(
    val discordChannel: String,
    val webhookUrl: String
) {
    /** toString with no sensitive info */
    fun toLoggable(): String {
        return "WebhookMapping(discordChannel='$discordChannel', webhookUrl='${webhookUrl.substring(0, 60)}')"
    }
}
