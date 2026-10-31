package com.studymate.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.studymate.app.R
import com.studymate.app.databinding.ActivityRegisterBinding
import com.studymate.app.ui.umum.pesanValidasi
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.utama.MainActivity
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.launch

/** Layar pendaftaran akun baru mahasiswa dengan pilihan program studi dan semester. */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: ViewModelAuth by viewModels {
        PabrikViewModel { ViewModelAuth(wadahAplikasi.repositoriAutentikasi) }
    }

    /** Menginisialisasi formulir registrasi, dropdown prodi/semester, serta pengamat state. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()

        binding.toolbarDaftar.setNavigationOnClickListener { finish() }
        binding.tombolMasukDiSini.setOnClickListener { finish() }

        val adapterProgramStudi = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            resources.getStringArray(R.array.daftar_program_studi)
        )
        (binding.inputProgramStudi.editText as? MaterialAutoCompleteTextView)
            ?.setAdapter(adapterProgramStudi)

        val adapterSemester = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            resources.getStringArray(R.array.daftar_semester)
        )
        (binding.inputSemester.editText as? MaterialAutoCompleteTextView)
            ?.setAdapter(adapterSemester)

        binding.tombolDaftarAkun.setOnClickListener {
            sembunyikanPapanKetik()
            viewModel.daftar(
                namaLengkap = binding.inputNama.editText?.text?.toString().orEmpty(),
                email = binding.inputEmailDaftar.editText?.text?.toString().orEmpty(),
                kataSandi = binding.inputKataSandiDaftar.editText?.text?.toString().orEmpty(),
                programStudi = binding.inputProgramStudi.editText?.text?.toString().orEmpty(),
                semester = binding.inputSemester.editText?.text?.toString()?.toIntOrNull()
            )
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateUi.collect(::tampilkanState)
            }
        }
    }

    /** Merender error validasi, status loading, dan navigasi ke [MainActivity] setelah sukses. */
    private fun tampilkanState(state: StateUiAuth) {
        binding.inputNama.error = state.kesalahan[BidangAuth.NAMA]?.let {
            getString(pesanValidasi(it))
        }
        binding.inputEmailDaftar.error = state.kesalahan[BidangAuth.EMAIL]?.let {
            getString(pesanValidasi(it))
        }
        binding.inputKataSandiDaftar.error = state.kesalahan[BidangAuth.KATA_SANDI]?.let {
            getString(pesanValidasi(it))
        }
        binding.inputProgramStudi.error = state.kesalahan[BidangAuth.PROGRAM_STUDI]?.let {
            getString(pesanValidasi(it))
        }
        binding.inputSemester.error = state.kesalahan[BidangAuth.SEMESTER]?.let {
            getString(pesanValidasi(it))
        }

        binding.teksKesalahanUmumDaftar.isVisible = state.kesalahanUmum != null
        binding.teksKesalahanUmumDaftar.text = state.kesalahanUmum?.let {
            getString(pesanValidasi(it))
        }

        binding.progresDaftar.isVisible = state.sedangMemuat
        binding.tombolDaftarAkun.isEnabled = !state.sedangMemuat
        binding.inputNama.isEnabled = !state.sedangMemuat
        binding.inputEmailDaftar.isEnabled = !state.sedangMemuat
        binding.inputKataSandiDaftar.isEnabled = !state.sedangMemuat
        binding.inputProgramStudi.isEnabled = !state.sedangMemuat
        binding.inputSemester.isEnabled = !state.sedangMemuat
        binding.tombolMasukDiSini.isEnabled = !state.sedangMemuat

        if (state.berhasilDaftar) {
            Toast.makeText(this, R.string.daftar_berhasil, Toast.LENGTH_SHORT).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
            finish()
        }
    }

    /** Menutup papan ketik lunak yang sedang terbuka pada fokus aktif. */
    private fun sembunyikanPapanKetik() {
        val fokus = currentFocus ?: return
        getSystemService(Context.INPUT_METHOD_SERVICE)
            ?.let { it as InputMethodManager }
            ?.hideSoftInputFromWindow(fokus.windowToken, 0)
    }
}

