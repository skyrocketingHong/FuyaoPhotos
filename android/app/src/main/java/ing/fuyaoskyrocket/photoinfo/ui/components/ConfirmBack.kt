package ing.fuyaoskyrocket.photoinfo.ui.components

import ing.fuyaoskyrocket.ui.component.FuyaoBackHandler
import ing.fuyaoskyrocket.ui.component.FuyaoConfirmDialog
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import ing.fuyaoskyrocket.photoinfo.R

/** Toolbar and committed back gestures share one confirmation; cancellation changes nothing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberConfirmedBack(onConfirmed: () -> Unit, enabled: Boolean = true, hasChanges: Boolean = true, handleCleanBack: Boolean = false,
    title: Int = R.string.discard_title, message: Int = R.string.discard_message,
    confirmLabel: Int = R.string.discard_return): () -> Unit {
    var show by rememberSaveable { mutableStateOf(false) }
    val currentConfirm by rememberUpdatedState(onConfirmed)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentChanges by rememberUpdatedState(hasChanges)
    LaunchedEffect(hasChanges) { if (!hasChanges) show = false }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val requestBack: () -> Unit = {
        if (currentEnabled && !show) {
            if (currentChanges) show = true else currentConfirm()
        }
    }
    FuyaoBackHandler(
        enabled = enabled && (hasChanges || handleCleanBack) && !show &&
            !WindowInsets.isImeVisible && lifecycle == Lifecycle.State.RESUMED,
        onBack = requestBack,
    )
    FuyaoConfirmDialog(
        visible = show && hasChanges,
        title = stringResource(title),
        message = stringResource(message),
        accept = stringResource(confirmLabel),
        cancel = stringResource(R.string.continue_editing),
        onAccept = {
            if (show) {
                show = false
                if (currentEnabled && currentChanges) currentConfirm()
            }
        },
        onDismiss = { show = false },
    )
    return requestBack
}
