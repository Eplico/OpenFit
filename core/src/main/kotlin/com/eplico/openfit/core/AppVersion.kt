package com.eplico.openfit.core

/** Version names like "0.7.0" (or release tags like "v0.7.0"), compared number by number. */
object AppVersion {
    /** The numeric parts of [version], or null if it isn't a dotted version. */
    fun parts(version: String): List<Int>? {
        val clean = version.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        if (clean.isEmpty()) return null
        return clean.split('.').map { it.toIntOrNull() ?: return null }
    }

    /** True when [candidate] is a later version than [current]. Unreadable versions are never newer. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate) ?: return false
        val b = parts(current) ?: return true
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
