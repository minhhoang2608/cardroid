---
name: testing-strategy
description: Cardroid tests – plain-Java unit tests on the PC (tests/run.sh, no Android device, no Gradle), read-only golden bubble frames in tests/golden, the APK build in CI, and the real-device checklist for everything only the phone and the car can show. Load when writing or judging tests.
---

# Testing strategy

| Level       | Tool                                       | Where                           | Runs in        | Covers                                                                   |
| ----------- | ------------------------------------------ | ------------------------------- | -------------- | ------------------------------------------------------------------------ |
| Unit        | `tests/run.sh unit` (plain Java, `Check`)  | `tests/java/vn/cardroid/`       | CI on every PR | `Board` (cell order, signs in force), `Kinds`, other pure logic          |
| Golden      | `tests/run.sh golden` (`ReaderGoldenTest`) | frames in `tests/golden/bubble` | CI on every PR | what `Reader` reads from real and synthetic Vietmap bubbles, human-owned |
| Build       | `app/build.sh`                             | `app/`                          | CI on every PR | the APK compiles, resources link, it is signed (debug key in CI)         |
| Real device | human, "Real-device checklist" issue       | phone + Android Auto            | after merge    | live bubble, the slot in the car or the desktop head unit, Shizuku       |

There is no emulator E2E: the reader needs Shizuku and a running Vietmap, and the slot is drawn on Android Auto's virtual display. Every acceptance criterion maps to a unit or golden test when it can; only what truly needs the phone or the car is a real-device check.

## Unit tests

- Pure classes are compiled straight from `app/src` by `tests/run.sh` (today `Board`, `Kinds`, `Reader`). They must not import `android.*`. To test new logic, put it in a pure class and add that file to `PURE` in `tests/run.sh` (an infra change: Dev Fullstack, or say so in the PR).
- A test class is `final class XTest { static void run() { Check.test("name", () -> { … }); } }` using `Check.eq(what, got, want)`, `Check.ok(what, cond)` and `Check.fail(msg)`. Register it in `Check.main` under `unit`.
- Logic that needs Android (`LiveAlert`, `SlotArt`, services) is kept thin; move the decision into a pure helper and test that.
- Java 11 language level (`--release 11`), UTF-8 sources, no test libraries.

## Golden bubble frames (`tests/golden/`, read-only for agents)

- One case = a 700×1400 PNG (what the reader captures) + a JSON with `expected` values. `tests/golden/README.md` defines the fields (`found`, `red`, `limit`, `speed`, `sign`, `signDistance`, `camera`, `cameraDistance`, `extras`).
- `real-*` frames come from the phone; `synthetic-*` frames are drawn from Vietmap's icons for cases the drives did not show.
- Agents never create, edit or delete files here (hooks block it). A reader change that needs a new case, or a case that looks wrong, is reported as `blocked` with the frame needed and the values expected. Humans add cases.
- A change to `Reader` or `app/assets/templates.txt` must keep every golden case green. Never "fix" a failing case by loosening a threshold until a wrong value passes: the reader must answer `?` instead of guessing.

## Only on the real phone or in the car (`test:real-device`)

Reading the live Vietmap bubble while driving, how the slot looks on Android Auto (car or desktop head unit), Shizuku start and restart, the dim screen and touch lock, screen off, incoming calls, reconnecting the car, restarting the phone, battery and heat. The Tester lists these on the shared "Real-device checklist" issue; a human checks them with the APK from the latest CI run on `main` (artifact `cardroid-apk`).

## Rules

- Tests are deterministic: no clock, network or randomness without injecting it.
- A bug fix starts with a failing regression test (or, for the reader, a golden case a human adds first).
- Never weaken or skip an existing test to get green. Never touch `tests/golden/`.
