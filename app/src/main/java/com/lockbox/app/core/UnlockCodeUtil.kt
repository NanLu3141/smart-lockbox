package com.lockbox.app.core

/**
 * 基于硬件 MAC 与预置主密钥的离线 16 位解锁码派生与校验
 */
object UnlockCodeUtil {
    private const val MASTER_SALT = "ANTIGRAVITY_LOCKBOX_V4_SALT_2026"
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    private fun fnv1a32(str: String): Long {
        var h = 0x811c9dc5L
        for (ch in str) {
            h = h xor ch.code.toLong()
            h = (h * 0x01000193L) and 0xFFFFFFFFL
        }
        return h
    }

    fun generateRandomSeed4(): String {
        return (1..4).map { ALPHABET.random() }.joinToString("")
    }

    fun derive16(macAddress: String?, seed4Input: String): String {
        val cleanMac = (macAddress ?: "UNBOUND").uppercase()
        val seed4 = seed4Input.uppercase().filter { it in ALPHABET }.padEnd(4, 'X').take(4)
        val out = StringBuilder(seed4)
        for (block in 0 until 3) {
            var h = fnv1a32("$cleanMac|$seed4|$MASTER_SALT|$block")
            for (i in 0 until 4) {
                val idx = (h % ALPHABET.length).toInt()
                out.append(ALPHABET[idx])
                h = ((h / ALPHABET.length) xor fnv1a32("${out}|$i")) and 0xFFFFFFFFL
            }
        }
        return out.toString()
    }

    fun verify(macAddress: String?, inputCode: String): Boolean {
        val normalized = inputCode.uppercase().replace("-", "").replace(" ", "")
        if (normalized.length != 16) return false
        val expected = derive16(macAddress, normalized.take(4))
        return normalized == expected
    }

    fun format(code16: String): String {
        return code16.replace("-", "").chunked(4).joinToString("-")
    }
}
