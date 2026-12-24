package com.mawrid.quran.util

import android.util.Log
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight ring buffer for on-device testing.
 *
 * Writes always go to Logcat under tag `MawridQuran`.
 * The last [CAPACITY] lines are also kept in memory so the reader
 * can show them when the debug overlay preference is on.
 */
object MawridDebug {
    private const val TAG = "MawridQuran"
    private const val CAPACITY = 40

    private val lock = Any()
    private val ring = ArrayDeque<String>(CAPACITY)
    private val linesFlow = MutableStateFlow<List<String>>(emptyList())

    /** Snapshot of recent lines (newest last). */
    val lines: StateFlow<List<String>> = linesFlow.asStateFlow()

    /** Last engine path reported by the reader ("qpc" | "unicode" | …). */
    private val engineRef = AtomicReference("—")
    private val engineFlow = MutableStateFlow("—")
    val engine: StateFlow<String> = engineFlow.asStateFlow()

    fun setEngine(path: String) {
        engineRef.set(path)
        engineFlow.value = path
        i("engine=$path")
    }

    fun i(message: String) {
        Log.i(TAG, message)
        push("I $message")
    }

    fun w(message: String, t: Throwable? = null) {
        if (t != null) Log.w(TAG, message, t) else Log.w(TAG, message)
        push("W $message${t?.let { ": ${it.message}" } ?: ""}")
    }

    fun e(message: String, t: Throwable? = null) {
        if (t != null) Log.e(TAG, message, t) else Log.e(TAG, message)
        push("E $message${t?.let { ": ${it.message}" } ?: ""}")
    }

    private fun push(line: String) {
        val stamp = System.currentTimeMillis() % 100_000
        val entry = "$stamp $line"
        synchronized(lock) {
            if (ring.size >= CAPACITY) ring.removeFirst()
            ring.addLast(entry)
            linesFlow.value = ring.toList()
        }
    }
}
