# Local signing candidate — 0.5.0

Verified 11 December 2026. Package com.garmentiva.app, code 6, non-debuggable, min API 26/target 35, no INTERNET permission. APK Signature Scheme v2 verifies.

- APK SHA-256: `509f515788c27d8b9baa99e87c0334d62ee90e212b470e2d32be08496640f44b`
- Certificate SHA-256: `1ba79f73db72a9b62a2678b335df9dd12d834af678c009bca3cfad3c4ca2e1b9`
- APK bytes: 11427604

All seven actual-APK acceptance/rejection checks passed for the current candidate. The wrapper's dotted Gradle property is now quoted for PowerShell; its initially rejected invocation is preserved as a diagnostic. The successful build used the existing dedicated provisional key, single-use Gradle and in-process Kotlin compilation. No new key was generated and no private key/password was delivered or registered with a store.

The upgrade smoke pinned the installed 0.4.1 APK hash and the same certificate before a replace install on GarmentivaRelease_API36. The installed 0.5.0 hash was checked, package UID stayed unchanged, launch succeeded and current notification settings rendered. No clear/uninstall was requested. Wrong-installed-hash and physical-device guard probes rejected before installation. Evidence is in release-candidate-upgrade/0.5.0. This is bounded upgrade/launch/navigation evidence; it is not complete data-preservation testing, all product journeys or Fire certification. The original fresh-install 0.4.1 smoke remains historical.

Owner identity review and portable secure key backup remain required before commercial use. Recognition, licensing, translations, purchasing, legal/export and device/product gates remain open. No binary was uploaded to Amazon; no release was submitted or published.
