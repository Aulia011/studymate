package com.studymate.app.data.model

import com.google.firebase.firestore.Exclude

/** Model profil pengguna StudyMate termasuk inisial fallback dan avatar Base64 terkompresi. */
data class Pengguna(
    val uid: String = "",
    val namaLengkap: String = "",
    val email: String = "",
    val programStudi: String = "",
    val semester: Int = 1,
    val fotoProfil: String? = null,
    val diperbaruiPada: Long = System.currentTimeMillis()
) {
    @get:Exclude
    val inisial: String
        get() = namaLengkap
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "SM" }
}

