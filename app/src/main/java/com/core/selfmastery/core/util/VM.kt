package com.core.selfmastery.core.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.core.selfmastery.CoreApp
import com.core.selfmastery.di.AppContainer

/** Tiny factory helper so every ViewModel gets the AppContainer without DI-framework boilerplate. */
object VM {
    inline fun <reified T : ViewModel> factory(
        crossinline create: (AppContainer) -> T,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CoreApp
                create(app.container)
            }
        }
}
