// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DateTimeException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class CallbackAction {
    NEW,
    SAVE,
    CANCEL,
    EDIT,
    COMPLETE,
    SNOOZE,
    DELETE,
    DIAL,
    CONFIRM_DELETE,
    CONFIRM_DIAL,
    DISMISS,
    SHOW_COMPLETED,
    NEWER,
    OLDER,
    PERMISSION,
    NOTIFICATION_SETTINGS,
}

@Immutable
internal data class CallbackUiState(
    val rows: List<CallbackRecord> = emptyList(),
    val count: Int = 0,
    val page: Int = 0,
    val pages: Int = 1,
    val completed: Boolean = false,
    val busy: Boolean = false,
    val notificationAccess: CallbackNotificationAccess =
        CallbackNotificationAccess.PERMISSION_REQUIRED,
    val draft: CallbackDraft? = null,
    val dialog: CallbackRecord? = null,
    val dial: Boolean = false,
    val pickingContact: Boolean = false,
    val contactChoices: CallbackPhoneChoices? = null,
    @get:StringRes val status: Int = R.string.callback_ready,
)

@HiltViewModel
internal class CallbackQueueViewModel
@Inject
constructor(
    private val store: CallbackStore,
    private val coordinator: CallbackCoordinator,
    private val notifications: CallbackNotifications,
    private val contacts: CallbackContacts,
) : ViewModel() {
    private val state = MutableStateFlow(CallbackUiState())
    val uiState = state.asStateFlow()
    private var records = emptyList<CallbackRecord>()
    private var editing: CallbackRecord? = null
    private var contactDraft: CallbackDraft? = null

    init {
        viewModelScope.launch {
            try {
                store.observe().collect {
                    records = it
                    present()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                state.value = state.value.copy(status = R.string.callback_read_failed)
            }
        }
    }

    fun refreshNotificationAccess() {
        state.value = state.value.copy(notificationAccess = notifications.access())
    }

    fun resume() {
        refreshNotificationAccess()
        viewModelScope.launch {
            try {
                coordinator.reconcile()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                state.value = state.value.copy(status = R.string.callback_reminder_retry)
            }
        }
    }

    fun pause() {
        if (state.value.contactChoices != null) chooseContactNumber(null)
        state.value = state.value.copy(dialog = null)
    }

    fun beginContactPick(launch: () -> Unit) {
        val current = state.value
        if (current.busy || contactDraft != null) return
        contactDraft = current.draft ?: return
        state.value = current.copy(pickingContact = true)
        try {
            launch()
        } catch (_: RuntimeException) {
            chooseContactNumber(null)
            reportStatus(R.string.callback_contact_unavailable)
        }
    }

    fun contactResult(uri: Uri?) {
        val expected = contactDraft ?: return
        if (uri == null) {
            chooseContactNumber(null)
            return
        }
        viewModelScope.launch {
            val numbers =
                try {
                    contacts.numbers(uri)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: RuntimeException) {
                    emptyList()
                }
            if (contactDraft !== expected) return@launch
            state.value = state.value.copy(contactChoices = CallbackPhoneChoices(numbers))
            when (numbers.size) {
                0 -> {
                    chooseContactNumber(null)
                    reportStatus(R.string.callback_contact_unavailable)
                }

                1 -> chooseContactNumber(numbers.single())

                else -> Unit
            }
        }
    }

    fun chooseContactNumber(number: String?) {
        val expected = contactDraft
        contactDraft = null
        val current = state.value
        val draft = current.draft
        val sameField = draft?.id == expected?.id && draft?.number == expected?.number
        val selected = number?.takeIf { it in current.contactChoices?.numbers.orEmpty() }
        val resolved =
            if (sameField && selected != null && !current.busy) {
                draft?.copy(number = selected)
            } else {
                draft
            }
        state.value = current.copy(draft = resolved, pickingContact = false, contactChoices = null)
    }

    fun draft(value: CallbackDraft) {
        if (state.value.busy || state.value.draft == null) return
        if (
            value.label.length > CallbackPolicy.MAX_LABEL ||
                value.number.length > CallbackPolicy.MAX_NUMBER
        ) {
            return
        }
        if (
            value.date.length <= CallbackPolicy.DATE_LENGTH &&
                value.time.length <= CallbackPolicy.TIME_LENGTH
        ) {
            state.value = state.value.copy(draft = value)
        }
    }

    fun act(action: CallbackAction, row: CallbackRecord?, annotationId: String?) {
        if (state.value.busy || state.value.pickingContact) return
        when (action) {
            CallbackAction.NEW -> {
                editing = null
                state.value =
                    state.value.copy(
                        draft = CallbackPolicy.fresh(System.currentTimeMillis(), annotationId),
                    )
            }

            CallbackAction.EDIT ->
                if (row != null) {
                    editing = row
                    state.value = state.value.copy(draft = CallbackPolicy.edit(row))
                }

            CallbackAction.CANCEL -> {
                editing = null
                state.value = state.value.copy(draft = null)
            }

            CallbackAction.SAVE -> save()

            CallbackAction.COMPLETE -> if (row != null) change { coordinator.complete(row) }

            CallbackAction.SNOOZE -> if (row != null) change { coordinator.snooze(row) }

            CallbackAction.DELETE,
            CallbackAction.DIAL ->
                state.value = state.value.copy(dialog = row, dial = action == CallbackAction.DIAL)

            CallbackAction.DISMISS -> state.value = state.value.copy(dialog = null)

            CallbackAction.CONFIRM_DELETE ->
                state.value.dialog?.let { selected ->
                    state.value = state.value.copy(dialog = null)
                    change { coordinator.delete(selected) }
                }

            CallbackAction.SHOW_COMPLETED -> {
                state.value = state.value.copy(completed = !state.value.completed, page = 0)
                present()
            }

            CallbackAction.NEWER,
            CallbackAction.OLDER -> {
                val step = if (action == CallbackAction.NEWER) -1 else 1
                state.value =
                    state.value.copy(
                        page = (state.value.page + step).coerceIn(0, state.value.pages - 1),
                    )
                present()
            }

            CallbackAction.PERMISSION,
            CallbackAction.NOTIFICATION_SETTINGS,
            CallbackAction.CONFIRM_DIAL -> Unit
        }
    }

    fun takeDialNumber(): String? {
        val row = state.value.dialog ?: return null
        if (!state.value.dial) return null
        state.value = state.value.copy(dialog = null)
        val current = records.find { it.id == row.id }
        if (current == null || current.revision != row.revision || current.number != row.number) {
            return null
        }
        return row.number?.let(CallbackPolicy::dialable)
    }

    fun reportStatus(@StringRes message: Int) {
        state.value = state.value.copy(status = message)
    }

    private fun save() {
        val draft = state.value.draft ?: return
        change(closeEditor = true) { coordinator.save(draft, editing) }
    }

    private fun change(closeEditor: Boolean = false, operation: suspend () -> CallbackChange) {
        state.value = state.value.copy(busy = true)
        viewModelScope.launch {
            try {
                val result = operation()
                if (closeEditor && result != CallbackChange.CONFLICT) {
                    editing = null
                    state.value = state.value.copy(draft = null)
                }
                state.value =
                    state.value.copy(
                        status =
                            when (result) {
                                CallbackChange.SAVED -> R.string.callback_saved
                                CallbackChange.REMINDER_RETRY -> R.string.callback_reminder_retry
                                CallbackChange.DELETION_RETRY -> R.string.callback_delete_retry
                                CallbackChange.CONFLICT -> R.string.callback_conflict
                            },
                    )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalArgumentException) {
                state.value = state.value.copy(status = R.string.callback_invalid)
            } catch (_: DateTimeException) {
                state.value = state.value.copy(status = R.string.callback_invalid)
            } catch (_: RuntimeException) {
                state.value = state.value.copy(status = R.string.callback_save_failed)
            } finally {
                state.value = state.value.copy(busy = false)
            }
        }
    }

    private fun present() {
        val selected = records.filter { it.pending != state.value.completed }
        val pages = ((selected.size - 1).coerceAtLeast(0) / CallbackPolicy.PAGE_SIZE) + 1
        val page = state.value.page.coerceAtMost(pages - 1)
        state.value =
            state.value.copy(
                rows =
                    selected.drop(page * CallbackPolicy.PAGE_SIZE).take(CallbackPolicy.PAGE_SIZE),
                count = selected.size,
                page = page,
                pages = pages,
            )
    }
}
