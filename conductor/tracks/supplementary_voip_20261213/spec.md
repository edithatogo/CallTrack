# Track 34 — Supplementary VoIP discovery

R37 · Measure supplementary call evidence on synthetic data only.

## Acceptance

Count false positives, missed calls, attribution errors, timing, exposed fields and enterprise restrictions. No notification listener, audio capture or write authority.

## Synthetic comparison, 13 December 2026

Run `.venv/bin/python qualification/research/voip_fixture.py` and
`.venv/bin/python -m unittest discover -s tests -p test_supplementary_voip.py`.
The [fixture](../../../qualification/research/voip_fixture.py) uses invented
categories, timestamps and labels. A category-only classifier identified two
calls and misclassified one group reminder. It missed a service-category call
and an enterprise-withheld notification. The message was correctly ignored.
Of two detected calls, one label identified the caller correctly. Timestamps
differed by 3 and 8 seconds. Three visible labels exposed information.

These six constructed cases illustrate failure modes. They cannot estimate
population accuracy or device compatibility. The enterprise block is a fixture
assumption. Keep this experiment outside the APK. No notification or audio cue
can establish a source row, a destination or permission to write.
