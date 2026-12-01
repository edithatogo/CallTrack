# First increment: generic Journal launcher entry

Decision date: 1 December 2026 (Australia/Brisbane). Inspected main:
`4d964fe16eb4fd29a174169e27fb08bff374ae8f`, containing planning PR #179.
This is Track 32's implementation lane; the single integrator owns receiving
main and merging. No home, journal, callback, portability or delivery model is
changed by this increment.

## Decision and owner handoffs

Implement one generic static **Journal** shortcut. Reuse the existing
`CallJournalScreen`, Material 3 scaffold and explicit permission/load/export
actions. Its optional Notes navigation link is omitted in this standalone entry.
`CallJournalViewModel.resume()` only checks permission and updates
in-memory state; `AnnotationViewModel` has no constructor read/write work.
Opening Journal does not load call history, request permissions or authorize a
provider, authored-note, reminder or document write.

The originally planned callback and delivery-review shortcuts need owner
handoffs before they meet this request's no-implicit-write condition:

- Track 30: `CallbackQueueViewModel.resume()` calls
  `CallbackCoordinator.reconcile()`, which can cancel/reschedule work and mark
  reminder state. Agree and qualify a read-only entry contract before exposing
  a generic callback shortcut. Preserve the existing recovery behavior.
- Delivery/recovery owner: `ReceiptRecoveryViewModel.load()` calls
  `SqliteLedger.expirePayloads(...)`. Agree and qualify a read-only entry contract
  before exposing delivery review. Do not remove retention from this lane.

This is a sequencing adjustment under the user's bounded-increment instruction,
not completion of opportunity 6 or removal of either requested destination.
The widget and other nine opportunities remain separately scoped in the
[execution plan](opportunity-plan.md).

## Platform boundary

Android's [static-shortcut documentation](https://developer.android.com/develop/ui/compose/system/shortcuts/creating-shortcuts)
provides generic APK-packaged entries without another dependency.
[Shortcut task guidance](https://developer.android.com/develop/ui/compose/system/shortcuts/managing-shortcuts)
states that the first static intent always receives `NEW_TASK | CLEAR_TASK` and
recommends a trampoline with empty task affinity to protect an existing task.
[Launcher metadata is visible to the launcher](https://developer.android.com/develop/ui/compose/system/shortcuts),
so only a constant shortcut ID, localized generic labels, fixed icon and explicit
generic action/component are published.

Use a tiny exported `LauncherShortcutActivity` with empty task affinity, no
intent filters and no visible UI. Accept one fixed action; unknown actions finish
without navigation. Construct a fresh explicit intent for an internal
`JournalShortcutActivity`; never copy incoming extras, URI, selector, clip data,
flags or caller-selected components. Forward only `NEW_TASK | SINGLE_TOP`.
A recreated trampoline must not replay a launch.

The internal Journal entry has a distinct application-relative task affinity.
It reuses the existing standalone Journal screen and Material 3 scaffold.
Reopening the shortcut resumes that task rather than clearing its draft/review
state or the ordinary application's task. It deliberately omits the optional
Notes navigation link: the full navigation graph would allow Journal → Notes →
Callbacks, where later shortcut resume could reconcile reminders. Inline journal
annotations remain user-directed. Sensitive transient state still follows the
existing journal/annotation process-recovery rules; this does not add disk
persistence for drafts. Device task reuse and process behavior require native
qualification; source inspection alone does not establish them.

Static shortcut intent package names must be literal, not string resources or
manifest placeholders. Provide source-set resource overlays for development,
community release and benchmark IDs already defined in `app/build.gradle.kts`.
The existing source-set wiring and signing configuration remain unchanged.

## Acceptance

Run host metadata contracts for explicit intent targets, all three package
variants, generic resource labels and exported/task boundaries. Run the focused
Robolectric boundary tests for unknown actions, contaminated input, safe flags
and recreation. Native acceptance must verify actual packaged shortcuts,
permission-denied entry, no automatic loading/writes, repeat launch without task
or draft loss, recreation, process restart, Up/Back behavior, launcher updates,
keyboard, TalkBack, 48 dp targets, large text, RTL and compact/expanded windows.

No permission prompts, model downloads, device/account actions, real records,
signing operations or release acceptance are authorized by the implementation
itself. Evidence and remaining limits belong to [the handoff](handoff.md).
