# MedStudy 1.2.14

Version code28; package com.medstudy.app; DBschema3.

858 RU corrections, 64 existing UZ corrections, 100 source-backed new UZ equivalents. 9,468 heads, 7,914 UZ, 9,468 RU and 7,814 EN. 1,554 still RU-only. Explicit UZ–RU scope with provenance validation allows a reliable Uzbek equivalent without inventing English.

All author-provided translations, all Latin heads, all English fields and original book evidence are unchanged versus1.2.13. Full audit, patch history and unresolved review queue: dictionary/quality-1.2.14. DICTIONARY_1_2_14.md explicitly documents limits: this is source alignment and targeted editing, not complete medical expert validation.

Validation:
- assembleDebug, testDebugUnitTest, lintDebug succeeded.
- 64 full-suite tests passed before the final10 Russian refinements; 6 focused dictionary/direction tests passed on the delivered catalog, covering every final1022 correction and partial language scope; zero failures/errors/skipped.
- Corrections and new UZ–RU terms searched in both directions; no invented English.
- Tampered reviewed values, invalid sources, repeated review ids, unknown scopes and unsupported expert claims rejected.
- Existing glossary fixtures, book evidence, media, downloads and UI flow regression tests passed.
- No lint errors.
- APK dictionary equals the project asset.
- Same debug signer SHA256: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.
- APK SHA256: 66b510313d42fba4af2c337870c74ba6b7f849e05331c3216f88ebda956ad4eb.

The initial incremental compilation encountered stale KSP generated output; a fresh app build completed. No application data or signing material was deleted. Build output/cache is excluded from the source archive.
