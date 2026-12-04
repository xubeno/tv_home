/* GPL-3.0-only. Television frontend for Clash Meta for Android. */
package com.github.kr328.clash

import java.net.URI

/** Pure display/session rules; no network calls or example configuration. */
internal object TvPolicy {
    enum class Latency { Unknown, Fast, Medium, Slow }
    fun latency(delay: Int): Latency = when {
        delay <= 0 || delay >= 65535 -> Latency.Unknown
        delay <= 100 -> Latency.Fast
        delay <= 200 -> Latency.Medium
        else -> Latency.Slow
    }
    fun latencyText(delay: Int): String = when {
        delay <= 0 -> "未测速"
        delay >= 65535 -> "超时"
        else -> "$delay ms"
    }
    fun groupType(type: String): String = when (type.lowercase().replace("-", "")) {
        "selector", "select" -> "手动选择"
        "urltest" -> "自动测速"
        "fallback" -> "自动回退"
        "loadbalance" -> "负载均衡"
        "relay" -> "链式代理"
        else -> "策略分组"
    }
    fun selectable(type: String): Boolean = type.equals("Selector", true) || type.equals("select", true)
    fun validSubscription(value: String): Boolean = try {
        val uri = URI(value.trim())
        uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()
    } catch (_: Exception) { false }
    fun resolvedLeaf(group: String, choices: Map<String, String>): String? {
        var current = group
        val visited = hashSetOf<String>()
        repeat(32) {
            if (!visited.add(current)) return null
            val next = choices[current] ?: return current
            if (next.isBlank()) return null
            current = next
        }
        return null
    }
    fun mayResume(wanted: Boolean, enabled: Boolean, savedBoot: Int, currentBoot: Int,
                  screenOff: Long, handledOff: Long): Boolean =
        wanted && enabled && savedBoot >= 0 && savedBoot == currentBoot && screenOff > handledOff
}
