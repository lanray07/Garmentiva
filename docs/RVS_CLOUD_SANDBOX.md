# App Tester receipt validation

On 12 December 2026, all three AmazonSandboxTest cases passed on the physical
KFTRWI Fire tablet (API 28). The purchase callback returned ALREADY_PURCHASED;
restore recovered the existing App Tester transaction. Amazon RVS Cloud Sandbox
returned HTTP 200 and matched its receipt ID, exact SKU and ENTITLED product type.
The response identified a test transaction, a non-beta sandbox receipt, no
cancellation and a valid purchase date. No new-purchase success is claimed.

The optional instrumentation calls the fixed HTTPS sandbox service, refuses
redirects, bounds response size and checks the response before passing. Its
export contains only status and booleans. Neither receipt/customer identifiers
nor the response body are retained in public evidence. The test always attempts
UNAVAILABLE cleanup for this SKU; it never sends FULFILLED or grants Premium.
The harness restored the original App Tester catalog byte for byte and restored
the sandbox property. It did not clear other products or the personal app.

Amazon documents that [RVS Cloud Sandbox](https://developer.amazon.com/docs/in-app-purchasing/rvs-cloud-sandbox)
accepts any nonempty developer-secret placeholder. This test therefore uses a
non-secret literal. It does not exercise the configured Cloudflare RVS_SECRET,
production RVS, LAT, authenticated customer ownership or benefit delivery.

Reproduce with the optional amazonSandboxTesting=true QA build, then run
`python scripts/run_amazon_sandbox_checks.py --serial G001KT0620330AWU --name cloud-sandbox-rvs`.
The existing App Tester catalog and installed App Tester are prerequisites.
Do not enable the sandbox endpoint or placeholder in the LAT/production Worker.

Evidence is retained in `deliverables/validation/rvs-cloud-sandbox/` with exact
APK/source hashes and raw three-case instrumentation results. Earlier receipt
transport evidence remains separate. Real LAT receipts, trusted binding/recovery,
durable Premium delivery/fulfilment, safety review and release signing remain
required. Purchases and unvalidated recognition remain disabled.
