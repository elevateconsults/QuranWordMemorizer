package store.jaranation.quranwordmemorizer.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch

/** Runs work that saves something. It finishes even when the page is left straight after the tap. */
internal fun ViewModel.saving(work: suspend () -> Unit) { viewModelScope.launch(NonCancellable) { work() } }
