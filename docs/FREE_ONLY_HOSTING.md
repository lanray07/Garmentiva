# Free-only hosting — owner constraint, 12 December 2026

Infrastructure spending authorization is **zero**. Do not activate paid plans,
trials that convert to paid service, metered overages, paid identity/email/SMS
services, or billing checkouts. Do not add a payment method for this project.
Do not request the rejected Zero Trust checkout again unless the owner changes
this instruction. This is a working constraint, not a configured account billing
cap or a guarantee about unrelated projects on the shared account.

## Existing resources

Keep the dedicated `garmentiva-billing-lat` Worker and EU D1 database on the
existing Workers Free plan. The QA HTTPS routes, Login with Amazon and approved
encrypted RVS secret are configured; Access remains inactive. The Zero Trust Free checkout was exited without submitting
it or checking the terms/overage authorizations. No subscription was activated.

Cloudflare documents a Free Workers limit of 100,000 requests/day and 10 ms CPU
per invocation. Exceeding the request limit returns error 1027; use fail-closed
routing for security-critical services. D1 Free rejects queries after its daily
read/write limits and prevents further storage operations at its storage limit.
These allowances are shared across the account, not reserved for Garmentiva.
Do not upgrade to keep a request working. Free-tier errors must leave paid
entitlements ungranted; never turn off authentication or receipt verification.

Sources checked on 12 December 2026:

- [Workers limits](https://developers.cloudflare.com/workers/platform/limits/)
- [D1 pricing and Free-limit behavior](https://developers.cloudflare.com/d1/platform/pricing/)

## Sign-in status and next implementation gate

The prepared Cloudflare Access/Managed OAuth path is **on hold** because the
observed activation requires payment details and future overage authorization.
The implementation remains disabled with blank public host configuration. Its
prepared settings must not be applied under the current cost constraint.

The selected replacement is Login with Amazon, which Amazon documents as a free
service. QA public-client PKCE and Worker audience-bound validation are implemented;
the QA client is registered and the Free Worker is deployed. Basic Fire sign-in, hosted verification, logout/re-sign-in and restart passed; wider auth/billing checks remain. See
[the free authentication implementation and handoff](FREE_AUTHENTICATION.md).
No paid email/SMS service or Zero Trust activation is needed. Default QA is still
unconfigured; an explicitly configured QA build can reach the deployed Worker. Its identity does not prove
ownership of an Amazon IAP customer ID. Purchases, scanner recognition and LAT
remain disabled/blocked.
