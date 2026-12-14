package com.tfassbender.gymbuddy.ui.common

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tfassbender.gymbuddy.AppContainer
import com.tfassbender.gymbuddy.GymBuddyApp

// @PublishedApi: used by the public inline function below.
@PublishedApi
internal val CreationExtras.container: AppContainer
    get() = (this[APPLICATION_KEY] as GymBuddyApp).container

/**
 * Creates a ViewModel with access to the [AppContainer] (manual wiring instead of a DI framework).
 * [key] separates instances of the same class, e.g. one per plan id.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: (AppContainer) -> VM,
): VM = viewModel(
    key = key,
    factory = viewModelFactory { initializer { create(container) } },
)
