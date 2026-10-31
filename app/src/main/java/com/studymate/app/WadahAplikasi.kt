package com.studymate.app

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.studymate.app.data.pengingat.PenjadwalPengingat
import com.studymate.app.data.preferensi.PengaturanAplikasi
import com.studymate.app.data.repository.AutentikasiFirebase
import com.studymate.app.data.repository.JadwalRepository
import com.studymate.app.data.repository.RepositoriAutentikasi
import com.studymate.app.data.repository.TugasRepository

/** Container manual untuk menyediakan dependensi tunggal Firebase, preferensi, pengingat, dan repository. */
class WadahAplikasi(context: Context) {

    private val konteksAplikasi = context.applicationContext
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    val pengaturanAplikasi = PengaturanAplikasi(konteksAplikasi)
    val penjadwalPengingat = PenjadwalPengingat(konteksAplikasi)
    val tugasRepository = TugasRepository(konteksAplikasi, firestore)
    val jadwalRepository = JadwalRepository(firestore)
    val repositoriAutentikasi: RepositoriAutentikasi =
        AutentikasiFirebase(konteksAplikasi, auth, firestore, penjadwalPengingat)
}

/** Mengambil instance [WadahAplikasi] dari konteks aplikasi aktif. */
val Context.wadahAplikasi: WadahAplikasi
    get() = (applicationContext as StudyMateApp).wadah

