# Human safety review for O. Bankole

The owner designated O. Bankole on 12 December 2026. This assigns the review;
it does not approve a translation or claim competence in any language. All
357 source/target pairs remain pending. No locale is enabled by this document.

The owner subsequently identified English as the review language. O. Bankole's
initial review surface is therefore [the English 21-entry packet](safety-review/en.md).
Per-key decisions, competence details and device/context findings have not yet
been supplied. Other languages still need identified review coverage. The owner explicitly
retained all 17 languages for the first commercial release on 12 December 2026;
English-only launch is not authorized.

The master brief requires: “Require appropriate human review of safety-critical
translated content before release.” Model-authored corrections and structural
tests are retained separately and do not meet that requirement.

For each packet, record the actual reviewer's name, language competence,
garment-care expertise or supporting garment-care reviewer, review date and
findings. Check the required meaning, original English and target wording at
every entry. Record APPROVE or NEEDS_CORRECTION against each source/target SHA-256.
Identify corrected wording explicitly; a correction changes that pair's hash
and requires review of the new wording. Unreviewed languages remain pending.

A reviewer may give one explicit batch decision for a named packet after checking
all 21 entries, identifying any exceptions. The matching fingerprints can then
be recorded automatically; there is no need to retype every hash. Selecting a
language or naming a reviewer is not that approval.

| Language | Exact 21-entry packet | Human decision |
| --- | --- | --- |
| English | [en](safety-review/en.md) | PENDING |
| French | [fr](safety-review/fr.md) | PENDING |
| Spanish | [es](safety-review/es.md) | PENDING |
| German | [de](safety-review/de.md) | PENDING |
| Italian | [it](safety-review/it.md) | PENDING |
| Brazilian Portuguese | [pt-BR](safety-review/pt-BR.md) | PENDING |
| Dutch | [nl](safety-review/nl.md) | PENDING |
| Polish | [pl](safety-review/pl.md) | PENDING |
| Arabic | [ar](safety-review/ar.md) | PENDING |
| Hindi | [hi](safety-review/hi.md) | PENDING |
| Japanese | [ja](safety-review/ja.md) | PENDING |
| Korean | [ko](safety-review/ko.md) | PENDING |
| Simplified Chinese | [zh-Hans](safety-review/zh-Hans.md) | PENDING |
| Traditional Chinese | [zh-Hant](safety-review/zh-Hant.md) | PENDING |
| Turkish | [tr](safety-review/tr.md) | PENDING |
| Indonesian | [id](safety-review/id.md) | PENDING |
| Swedish | [sv](safety-review/sv.md) | PENDING |

Check wording in the actual app, including the manual confirmation dialog,
restrictive and unknown instructions, laundry incompatibilities, stain triage,
care history, large fonts, right-to-left layouts, screen-reader labels and spoken
output where the device supports it. Name the device and app/source revision.
Report unavailable speech or inaccessible controls as findings, not passes.
The 15 additional languages are available only in a translation-preview QA build.

Return findings as a repository change or a clear written review identifying
locale, keys, matching fingerprints and the actual checks performed. Do not put
credentials, private garment photos or purchase receipts in public review files.
No email or invitation has been sent to the reviewer.
