# PASS — version 0.3.0

64 JVM cases and 30 Android cases on both physical Fire HD 10/API 28 and AOSP/API 36 passed. Current XML counts distinguish 94 unique cases from 124 executions. Device tests target `com.garmentiva.app.qa`; the personal Fire package version and UID remained unchanged.

Validated behaviors:

- Optional purchase data remains unknown until entered; schema upgrades do not fabricate purchase prices, wear history or fibre percentages.
- Composition permits unknown percentages and partial totals, rejects duplicate materials/invalid shares/totals over 100%, and normalizes signatures independently of ordering/decimal scale.
- Profile and composition updates are atomic and version guarded. They never update the current care record or its revision counter.
- Different recorded compositions block an existing shared load rather than relaxing care restrictions.
- Wear days are unique per garment/date; retries do not inflate counts, future/archived entries reject, and removal updates the recorded denominator.
- A £60 purchase with 30 recorded wear days produces £2.00 purchase cost per day; adding £15 actual repair spending produces £2.50. Zero wears/unknown purchase remain unavailable. Different currencies remain separate and block combined cost-per-wear output.
- Planned repair costs can remain unknown; completion requires an explicit cost, including zero for a free repair. Editing retains identity, uses a stale-version guard and counts its expense once.
- The UI journey from a planned repair to a completed £15 repair shows £65 **estimated** replacement cost avoided when the user's replacement estimate is £80.
- The purchase/wear UI persists a £60 price and counts duplicate entry of the same day once. The composition editor disables saving above 100% and accepts a valid correction.

Limits: wear counts mean recorded garment-days, not inferred usage or individual outings. They do not imply washing is needed. Financial views exclude laundry/unrecorded costs and never count hypothetical savings as income. Native date-picker selection and new French profile/repair layouts were not exercised; date validation/persistence and existing French workflows were tested separately. Profile/repair translations still need independent review. These are consumer records, not audited financial statements or evidence of recognition accuracy.
