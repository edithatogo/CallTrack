# Track 33 — Account-aware call sources

[Specification](spec.md) · [Plan](plan.md) · [Metadata](metadata.json) · [R36](../../requirements.md#account-aware-call-sources--13-december-2026)

The owner approved planning on 13 December 2026. Implementation is approved. Deploy only after the separate pilot passes qualification. No existing build has been qualified for R36.

The [14 December follow-up](qualification.md#routing-and-accessibility-follow-up-on-14-december-2026)
covers the local Android 17 implementation. Users can expand several SIMs
and participating apps together, choose a mode for each calendar and
preview selected calls before writing. Uncertain account bindings remain
on hold while unaffected routes continue. Physical acceptance is open.

## Ownership and evidence

See [current qualification and open checks](qualification.md).

- [Track 23](../android17_call_routing_20261125/plan.md) supplies the existing
  routing and import behaviour and owns real call and provider readback.
- [Track 31](../routing_rules_20261129/plan.md) supplies exclusions, preview
  and caller disclosure. These existing capabilities are the dependencies for
  development. Physical acceptance remains a separate result.
- [Track 32](../android17_frontier_20261130/plan.md) retains trigger qualification.
  The pilot adds a delayed scan after idle signals. Content-trigger promotion remains separate.
- [Track 5](../release_20261020/plan.md) retains signed release qualification,
  observation and publication. Keep route evidence tied to the build tested.

See the [route decisions](spec.md#approved-pilot-extension) and [implementation handoff](../android17_frontier_20261130/handoff.md).
