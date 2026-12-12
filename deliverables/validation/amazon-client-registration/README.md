# Amazon registration and IAP draft follow-up — 12 December 2026

The user signed into the in-app browser. Its developer session was confirmed;
the older Chrome task tab still had a signed-out session and was closed. The LWA
overview reported no Login with Amazon setup. The dedicated Garmentiva QA profile
form was filled using the prepared name/description/GitHub privacy policy. Save
was not clicked: confirmation to create persistent OAuth credentials is pending.
No client, return URL or public Worker route was created/configured.

The existing Premium item had a blank description and no icons. Truthful test-only
English/French descriptions and the original 512/114px app icons were saved. A
reload confirmed both descriptions; each locale's rendered images reported loaded
intrinsic dimensions 512x512 and 114x114. The console now says Ready to Submit.
The price remains the previously approved GBP4.99 test price. Submit IAP was never
clicked. This is draft completeness, not publication, actual benefit delivery or
LAT acceptance. The descriptions explicitly disclose the unvalidated test state.
See store/amazon-iap-test-draft.json for exact copy and source-image hashes.

Implementation commit 0f2d4df passed both Android and Cloudflare CI. Its retained
71 core/64 Fire/35 Worker results remain local/synthetic validation, not live sign-in
or RVS evidence. CI readback is under validation/free-amazon-auth/ci.json.

No paid plan, payment method, overage authorization, production app association,
real purchase or scanner activation occurred. All original live authentication,
independent ownership binding, receipt transport/delivery/RVS/fulfilment, signing,
privacy, safety translation and LAT distribution gates remain open.
