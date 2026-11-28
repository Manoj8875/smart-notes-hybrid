package com.manoj.smartnotes.data

/**
 * One note. Mirrors the web app's note shape exactly
 * (id / title / body / updated epoch-millis).
 */
data class Note(
    val id: String,
    val title: String,
    val body: String,
    val updated: Long,
)
