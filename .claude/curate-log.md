# curate log

## 2026-12-05 - 851fe004

reviewed: b32fa00f..851fe004 (82 commits, first run - last three months)
- companions: revise-claude-md skipped (curate was the conversation's first task); dream not available; claude-md-improver ran (78/100, one commands line added)
- memories: none - the memory dir was empty (851fe004 had already promoted everything)
- repo docs: README.md - script names start_dev_emulator.sh / start_dev_dns.sh -> start_emulator.sh / start_dns.sh; debug_cas lives in the development source set and manifest; dropped stale build.gradle.kts line numbers; noted the generator also mirrors the rail's content-description strings
- repo docs: docs/web-parity.md - reflowed broken hard wraps; status now "shipped in v9.12" instead of "no build has been run"; Who-tab rule now names canShowWho / canHighlightFaces (ScopeAccess check moved out of ButtonBar)
- repo docs: AGENTS.md - added a code map (layers, DI scopes, flavors, links to README and docs) and the per-variant unit-test / instrumented-test commands
- code comment: RandomPhotoWidget.kt - why it uses Dispatchers.IO directly (widget not injectable; an @EntryPoint would only serve tests it doesn't have) - confirmed intentional by the user
- for the user: nothing
