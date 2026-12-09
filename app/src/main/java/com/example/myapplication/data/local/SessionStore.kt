package com.example.myapplication.data.local

data class StoredSession(val accessToken: String, val refreshToken: String?)

interface SessionStore {
    fun save(accessToken: String, refreshToken: String?)
    fun load(): StoredSession?
    fun clear()
}
