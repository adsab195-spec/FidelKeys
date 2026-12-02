package app.fidelkeys.ime;

import android.view.View;

import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import androidx.lifecycle.ViewTreeViewModelStoreOwner;
import androidx.savedstate.SavedStateRegistryOwner;
import androidx.savedstate.ViewTreeSavedStateRegistryOwner;

/**
 * Attaches the lifecycle / view-model / saved-state owners to a view tree. Uses the static Java API,
 * which is stable across lifecycle + savedstate versions (the Kotlin extension functions moved between artifacts).
 */
public final class ViewTreeOwners {
    private ViewTreeOwners() {}

    public static void install(View root, LifecycleOwner lifecycle, ViewModelStoreOwner store, SavedStateRegistryOwner saved) {
        ViewTreeLifecycleOwner.set(root, lifecycle);
        ViewTreeViewModelStoreOwner.set(root, store);
        ViewTreeSavedStateRegistryOwner.set(root, saved);
    }
}
