package com.studymate.app.util

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras

/** Factory generik sederhana untuk membuat instance [ViewModel] dengan dependensi manual. */
class PabrikViewModel(private val pembuat: () -> ViewModel) : ViewModelProvider.Factory {

    /** Membuat instance [ViewModel] sesuai kelas yang diminta. */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = pembuat() as T
}

/** Factory generik untuk membuat [ViewModel] yang membutuhkan [SavedStateHandle]. */
class PabrikViewModelBerstatus(
    private val pembuat: (SavedStateHandle) -> ViewModel
) : ViewModelProvider.Factory {

    /** Membuat instance [ViewModel] beserta [SavedStateHandle] dari [CreationExtras]. */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
        pembuat(extras.createSavedStateHandle()) as T
}

