# Free-only hosting — owner constraint, 12 December 2026

Infrastructure spending authorization is **zero**. Do not activate paid plans,
trials that convert to paid service, metered overages, paid identity/email/SMS
services, or billing checkouts. Do not add a payment method for this project.
Do not request the rejected Zero Trust checkout again unless the owner changes
this instruction. This is a working constraint, not a configured account billing
cap or a guarantee about unrelated projects on the shared account.

## Existing resources

Keep the dedicated `garmentiva-billing-lat` Worker and EU D1 database on the
existing Workers Free plan. No route, Access application, RVS secret or live user
session is configured. The Zero Trust Free checkout was exited without submitting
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

A replacement identity flow must be independently validated as free without
automatic billing, compatible with Fire browsers/devices, and bound to the
correct app/client audience. No replacement provider has been registered or
enabled. Login with Amazon is a candidate for further evaluation, not an
implemented or cost-certified substitute. Its identity must not be treated as
proof of ownership of an Amazon IAP customer ID.

The next authentication work must preserve PKCE/state checks, encrypted local
credentials, logout/deletion behavior, server-side identity validation and rate
limits. Do not expose the currently Access-dependent Worker as a shortcut.
Scanner recognition, purchases and LAT distribution remain disabled/blocked.
