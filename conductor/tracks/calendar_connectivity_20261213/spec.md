# Track 35 — Extended calendar connectivity

R38 · Compare Graph and CalDAV against observed provider gaps.

## Acceptance

Assess consent, secrets, retry identity, reconciliation, offline recovery and maintenance. Retain the offline core. Any connector needs a separate decision and authorisation.

## Connector decision, 13 December 2026

Track 23 still needs a visible writable calendar and independent readback for
Outlook and DAVx5. Missing Android exposure and failed server synchronisation
are different diagnoses. Record the account profile, adapter state, test event
identity and redacted readback in the private receipt before attributing a gap.

| Route | Access and storage | Duplicate protection and offline recovery | Ongoing cost |
|---|---|---|---|
| Android Calendar Provider | Android calendar permissions. Existing sync adapter owns credentials. | Bind the calendar and ledger, read back the local event, then check the server independently. LOCAL calendars have no remote target. | Lowest. Test each eligible Google, Exchange, Outlook and DAVx5 calendar separately. |
| Microsoft Graph | [Event creation](https://learn.microsoft.com/en-us/graph/api/user-post-events?view=graph-rest-1.0) requires Calendars.ReadWrite for a delegated user calendar. A future client would need approved registration, tenant policy review, interactive consent and protected per-account token storage. | Use a stable [transactionId](https://learn.microsoft.com/en-us/graph/api/resources/event?view=graph-rest-1.0) on retries, reconcile ambiguous responses before replay, and retain user edits. Pause queued work on lost consent. | Client registration, SDK changes, expiry, throttling and enterprise restrictions. No credentials or consent requested. |
| Direct CalDAV | Confirm server discovery and supported authentication first. Any credential needs platform-backed protection and account-specific revocation. | Persist a UID and object path. Use [conditional creation and entity tags](https://www.rfc-editor.org/rfc/rfc4791#section-5.3.2). Reconcile conflicts before retrying queued work. | Server differences, discovery, timezone conversion and conflict handling. Prefer an existing DAVx5 calendar if available. |

Keep the offline core. No additional connector was approved. Reconsider only
after a reproducible provider limitation and a separate architectural decision.
No live service was queried and no app or tenant registration changed.
