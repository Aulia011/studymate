package com.studymate.app.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.studymate.app.R
import com.studymate.app.databinding.ActivityLoginBinding
import com.studymate.app.ui.umum.pasangEfekTekan
import com.studymate.app.ui.umum.pesanValidasi
import com.studymate.app.ui.umum.terapkanInsetSistem
import com.studymate.app.ui.umum.transisiMasukHalus
import com.studymate.app.ui.umum.umpanBalikKetuk
import com.studymate.app.ui.umum.umpanBalikKonfirmasi
import com.studymate.app.ui.utama.MainActivity
import com.studymate.app.util.KesalahanValidasi
import com.studymate.app.util.PabrikViewModel
import com.studymate.app.wadahAplikasi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Layar masuk pengguna menggunakan email/kata sandi atau akun Google (Credential Manager). */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: ViewModelAuth by viewModels {
        PabrikViewModel { ViewModelAuth(wadahAplikasi.repositoriAutentikasi) }
    }

    /** Menyiapkan tombol masuk email, tombol Google Sign-In, tautan daftar, dan pengamat state. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.terapkanInsetSistem()

        binding.tombolMasuk.pasangEfekTekan()
        binding.tombolMasuk.setOnClickListener {
            it.umpanBalikKetuk()
            sembunyikanPapanKetik()
            viewModel.masuk(
                binding.inputEmail.editText?.text?.toString().orEmpty(),
                binding.inputKataSandi.editText?.text?.toString().orEmpty()
            )
        }

        binding.tombolMasukGoogle.pasangEfekTekan()
        binding.tombolMasukGoogle.setOnClickListener {
            it.umpanBalikKetuk()
            sembunyikanPapanKetik()
            mulaiMasukGoogle()
        }

        binding.tombolDaftar.setOnClickListener {
            it.umpanBalikKetuk()
            startActivity(Intent(this, RegisterActivity::class.java))
            transisiMasukHalus()
        }

        binding.inputEmail.editText?.setOnFocusChangeListener { _, _ ->
            viewModel.hapusPesanKesalahan()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateUi.collect(::tampilkanState)
            }
        }
    }

    /** Memulai alur pemilihan akun Google melalui Credential Manager dan mengirim token ID. */
    private fun mulaiMasukGoogle() {
        val webClientId = dapatkanWebClientId()
        if (webClientId.isNullOrBlank()) {
            viewModel.tanganiKesalahanGoogle(KesalahanValidasi.GOOGLE_BELUM_KONFIGURASI)
            return
        }

        viewModel.mulaiMuatGoogle()
        lifecycleScope.launch {
            try {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val permintaan = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val hasil = CredentialManager.create(this@LoginActivity)
                    .getCredential(this@LoginActivity, permintaan)

                val kredensial = hasil.credential
                if (kredensial is CustomCredential &&
                    kredensial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val tokenGoogle = GoogleIdTokenCredential.createFrom(kredensial.data)
                    viewModel.masukDenganGoogle(tokenGoogle.idToken)
                } else {
                    viewModel.tanganiKesalahanGoogle(KesalahanValidasi.GOOGLE_GAGAL)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                android.util.Log.w("LoginActivity", "Google login dibatalkan pengguna", e)
                viewModel.tanganiKesalahanGoogle(KesalahanValidasi.GOOGLE_DIBATALKAN)
            } catch (e: GetCredentialException) {
                android.util.Log.e("LoginActivity", "Google CredentialManager error: ${e.message}", e)
                viewModel.tanganiKesalahanGoogle(KesalahanValidasi.GOOGLE_GAGAL)
            } catch (e: Exception) {
                android.util.Log.e("LoginActivity", "Google login error: ${e.message}", e)
                viewModel.tanganiKesalahanGoogle(KesalahanValidasi.GOOGLE_GAGAL)
            }
        }
    }

    @SuppressLint("DiscouragedApi")
    /** Mengambil Web Client ID OAuth dari resource jika sudah dikonfigurasi. */
    private fun dapatkanWebClientId(): String? {
        val directString = runCatching { getString(R.string.default_web_client_id) }.getOrNull()
        if (!directString.isNullOrBlank()) return directString

        val idRes = resources.getIdentifier("default_web_client_id", "string", packageName)
        if (idRes == 0) return null
        return getString(idRes).takeIf { it.isNotBlank() }
    }

    /** Memperbarui error validasi, status loading tombol, dan navigasi ke [MainActivity]. */
    private fun tampilkanState(state: StateUiAuth) {
        binding.inputEmail.error = state.kesalahan[BidangAuth.EMAIL]?.let {
            getString(pesanValidasi(it))
        }
        binding.inputKataSandi.error = state.kesalahan[BidangAuth.KATA_SANDI]?.let {
            getString(pesanValidasi(it))
        }

        binding.teksKesalahanUmum.isVisible = state.kesalahanUmum != null
        binding.teksKesalahanUmum.text = state.kesalahanUmum?.let { getString(pesanValidasi(it)) }

        binding.progresMasuk.isVisible = state.sedangMemuat
        binding.tombolMasuk.isEnabled = !state.sedangMemuat
        binding.tombolMasukGoogle.isEnabled = !state.sedangMemuat
        binding.inputEmail.isEnabled = !state.sedangMemuat
        binding.inputKataSandi.isEnabled = !state.sedangMemuat

        if (state.berhasilMasuk) {
            binding.root.umpanBalikKonfirmasi()
            Toast.makeText(this, R.string.masuk_berhasil, Toast.LENGTH_SHORT).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
            transisiMasukHalus()
            finish()
        }
    }

    /** Menutup papan ketik lunak dari view yang sedang memegang fokus. */
    private fun sembunyikanPapanKetik() {
        val fokus = currentFocus ?: return
        getSystemService(Context.INPUT_METHOD_SERVICE)
            ?.let { it as InputMethodManager }
            ?.hideSoftInputFromWindow(fokus.windowToken, 0)
    }
}
