package org.cssnr.parking.chat

import android.content.Context

/**
 * Configuration for the copyable support chat screen.
 *
 * [endpoint] is the `/chat` (or legacy `/`) endpoint of a cssnr/chat-server instance.
 * [authorization] is sent verbatim as the `Authorization` header when non-blank (for example
 * `"Basic Abc123="`), so the AI API key never has to live on the client device.
 * [storageKey] namespaces the local conversation file, letting one app host multiple chats.
 */
data class SupportChatConfig(
    val endpoint: String,
    val authorization: String? = null,
    val storageKey: String = "support-chat",
    val title: String = "Support Chat",
    val greeting: String = "Hi! How can I help you today?",
    val placeholder: String = "Ask a question…",
    /**
     * Sent as the Origin header. chat-server validates Origin against CORS_ORIGINS to
     * restrict which clients/domains can use the endpoint. Use a stable hostname and
     * whitelist it on the server (e.g. a host matching your CORS_ORIGINS pattern).
     */
    val origin: String = "https://parking.cssnr.com",
    /**
     * Optional app-specific context (app/device info, permissions, settings, etc.)
     * appended to the instructions on every message. Invoked fresh on each send so
     * values such as permissions and toggles stay current.
     */
    val contextProvider: (suspend (Context) -> String?)? = null,
)
