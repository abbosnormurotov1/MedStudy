# MedStudy 1.0.0 validation

BUILD SUCCESSFUL: assembleDebug, testDebugUnitTest, lintDebug.
34 tests, 0 failures/errors/skipped. Lint: 0 errors, 7 warnings. The7 warnings are dependency-version advisories; existing pinned Media3/Room/WorkManager versions retained rather than changing minimum-device support and database behavior during the UI release.

Verified in Robolectric:
- Three onboarding pages precede login for first users; RU switch before login and completion survives activity recreation. Existing accounts/guest sessions bypass onboarding. Language remains shared with authentication and settings.
- Home is initially selected, centered among five navigation destinations. Profile settings removed from profile actions; standalone settings language/theme persist. UZ/RU/EN subject/topic navigation, guest resource reading/bookmarks/completion, and empty subject-based book library still work.
- Source terminology fixture parses to exactly5,000 unique words/phrases over the full anatomy corpus;144 existing Uzbek glosses retained. Multiword/case/whitespace/Uzbek-apostrophe search and exact-phrase ranking checked. No fabricated entries. Network loss hides results, reconnect reloads, source failure shows Retry and recovers. Full corpus search UI checked.
- Video jump limits and account-specific persistent bookmarks checked. A–B repeat and real Media3 decoder/audio/fullscreen playback require physical-device validation; no physical phone or emulator was used for this release.
- Existing continuous PDF fullscreen, restored page/zoom/scroll, download checksums, migrations and avatar normalization tests passed.

Visual QA: native Android view rendering at411×891dp for home, onboarding, settings/light, settings/dark and dictionary phrase results. Previews are in docs/previews. No user desktop screenshots are included. Remote source HTTP200/body size1,668,673 and phrase presence also checked from the user's PC without focusing windows.

Network corpus is fetched from the fixed public TA2Viewer2.07 bundle and searched in memory. No remote JavaScript is executed. This release's dictionary has English source equivalents, with144 editorial Uzbek glosses; it does not have5,000 Uzbek translations. See DICTIONARY_SOURCES.md for source, selection, availability and attribution.

APK version1.0.0/code10; DBschema3 unchanged. Same signer as0.5–0.9: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b. Existing local data retained on upgrade. Private debug signing backup included only in source. No R2 uploads or billing changes; no foreground UI automation on the user's PC. Unigram delivery not performed in this request.

APK: 25601753 bytes.
SHA-256: 9ce824d144607ae81297e372320b010f20c2545b5c6671a17d5d302b2411c4d2
