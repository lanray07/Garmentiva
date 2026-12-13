# Trusted customer binding — controlled LAT pilot

The public certificate observed in Amazon's LAT console is recorded in
`store/amazon-appstore-signing.json`. The draft Download returned the original
developer-signed APK; it is not actual store-delivery proof. Independently check
the real LAT-delivered signature and origin before using the account's Amazon
certificate in an operator-reviewed binding plan. No real binding is created by
the saved draft, console certificate observation or local recovery tests.

No public binding endpoint, first-claim ownership rule or email match is added.
The current hosted main-package session pass established an authenticated but
unbound owner, without Premium access. No real customer binding has been created
by this work. A record/photo backup cannot transfer entitlement or OAuth state.

`scripts/trusted_binding_plan.py` prepares an **unapplied**, private LAT-only
operator plan. Production and sandbox enrollment are refused. The operator needs:

- A fresh real main-package installation downloaded from the active Amazon LAT,
  with its actual Amazon Appstore signing certificate, not the upload candidate's
  certificate. SDK PRODUCTION mode alone does not prove LAT distribution.
- The actual SDK customer and current authenticated account hash from that
  controlled installation. User-entered names/emails are not ownership proof.
- The separately read server-authenticated LWA subject, namespaced to the exact
  registered commercial LAT client. Its hash must match the authenticated app.
  A posted/client-selected provider subject cannot substitute for that lookup.
- A trusted operator's independent review of control of the same intended adult
  test account across provider login and the Appstore installation. The review
  names the exact evidence fingerprint and is at most five minutes old.

The SDK and LWA identifiers are not equated. The local helper validates inputs
and the review's scope/freshness; it cannot turn a self-report into independent
evidence. This is a manually reviewed pilot process, not remote device
attestation or a scalable production enrollment/recovery system.

The plan uses parameterized `INSERT ... ON CONFLICT DO NOTHING` and exact
post-insert verification. Existing account/customer ownership cannot be replaced,
updated, reassigned or transferred. The database's immutable trigger and unique
constraints remain required. An ownership conflict fails; it is not repaired by
deleting somebody else's link. Plans expire with their observation and must be
rebuilt against fresh evidence before any operator applies them.

Private subjects, customer IDs, approval material and generated parameters stay
outside Git in ACL-protected storage. The module has **no remote apply function**
and changes no deployed Worker or D1 database. Local SQLite tests exercise only
synthetic identities. Applying a real pair remains a separate reviewed security
action after actual device/distribution evidence is available.

A binding creates no grant. RVS must subsequently validate the exact account,
customer, receipt, SKU, LAT beta state and freshness. Only verified durable
delivery may permit the existing SDK fulfilment/reporting path. Production
identity, purchase/restore, ownership recovery and the full Premium benefit set
remain separate release requirements. No paid service is introduced.
