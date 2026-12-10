# PASS — implemented safety-rule tests

The actual core suite includes restrictive wash and drying cases, unknown/conflicting instructions, confirmation gating, no-model/no-suggestion behavior, conservative temperature/cycle selection, colour/fabric separation, wash-separately flags, special instruction review and all two-product mixtures. Bleach/ammonia and bleach/acid rejection have explicit cases. Prior treatment and unknown fabric require review.

Android tests verify that a saved load cannot start after a garment becomes do-not-wash or archived, and that unknown care cannot create a planned load. The manual label form cannot save without user confirmation; unknown records cannot enable a machine-load plan.

Version 0.2.0 adds tests for saved temperature/cycle revalidation, blocked resume after a stricter care update, atomic revision/current-record writes, stale-edit rejection, archive/history separation and cascaded deletion. The schema 1→2 fixture preserves garments, repair links, loads, membership and unknown confirmation dates; it does not invent missing care history. Timer state-transition tests verify pause/resume/extension/cancellation persistence, invalid transitions, bounds and explicit completion. Expiry never marks laundry completed.

# BLOCKED — recognition and reviewed treatment validation

No genuine label-recognition evaluation, per-class accuracy, chemical treatment recipes, independent textile review or safety-critical translation sign-off was performed. Passing deterministic tests does not satisfy these release gates or establish garment-damage risk as eliminated.
