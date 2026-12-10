# PASS — financial domain tests

Actual JUnit results are retained in `test-results/TEST-com.garmentiva.core.SafetyTest.xml`. Covered calculations include £80 replacement − £15 repair = £65 estimated cost avoided; £60 / 30 wears = £2.00; (£60 + £15) / 30 = £2.50; zero wears returns unavailable; 0.8 kWh × £0.25 = £0.20; identical linked expense IDs count once; conflicting duplicate IDs reject; GBP and EUR remain separate; mixed-currency comparison rejects; negative, oversized and unsupported-precision money rejects. Values use BigDecimal and persisted decimal strings.

Android tests also verify French decimal commas, English decimal points, ambiguous grouping rejection and whole-unit JPY display. These tests do not imply the domain-only energy/cost-per-wear calculators have completed UI flows.
