---
name: writing-tickets
description: Ticket templates (BA feature ticket and Tech Lead sub-ticket), acceptance-criteria style, sizing rules, labels and dependency syntax for Cardroid issues. Load when creating, rewriting, splitting or triaging tickets (BA, Tech Lead triage, Tester bugs).
---

# Writing tickets

Tickets come in two levels:

| Level          | Written by         | Content                                                                                       | Labels                                                          | Assigned?                                       |
| -------------- | ------------------ | --------------------------------------------------------------------------------------------- | --------------------------------------------------------------- | ----------------------------------------------- |
| **Feature**    | BA                 | What the user can do: user-facing, end-to-end acceptance criteria. No implementation details. | `type:feature`, `priority:*`, `status:triage` (**no `area:*`**) | No. Triage turns it into a parent (`type:epic`) |
| **Sub-ticket** | Tech Lead (triage) | One PR of technical work for one Dev area, with technical acceptance criteria                 | `type:feature` / `type:chore`, `priority:*`, `area:*`           | Yes, by area                                    |

Bugs filed by the Tester are single tickets. Triage adds `area:*` and marks them ready, or splits them when they span the app and the reader.

## Feature ticket template (BA)

```markdown
## Goal

As a <user>, I can <do something> so that <value>.

## Scope

**In scope**

- ...
  **Out of scope**
- ...
  **Source:** docs/plan.md § <section>

## Acceptance criteria

- [ ] AC1: Given <state>, when <user action>, then <what the user sees or what is saved>.
- [ ] AC2: ...

## Dependencies

Depends on #<n> <!-- feature-level only, e.g. settlement needs groups -->

## Notes

<Real-device checks (deeplink, camera, speech), golden cases needed, open questions.>
```

## Sub-ticket template (Tech Lead)

```markdown
Parent: #<feature>

## Goal

<The technical outcome of this PR in one or two sentences.>

## Scope

**In scope** (files/modules)

- ...
  **Out of scope**
- ...

## Acceptance criteria

- [ ] AC1: <technical, testable: function/endpoint/screen behaviour with concrete values> (covers feature AC2)
- [ ] AC2: ...

## Dependencies

Depends on #<n>

## Technical notes

<Classes to change, the reader field or kind name and its values, golden frames a human must add, real-device checks.>
```

Title: imperative and specific, with no area prefix. For example: "Read the no-overtaking sign into the lower cells".

## Splitting a feature (Tech Lead)

- Split by Dev area: `area:app` (Dev App), `area:reader` (Dev Reader), `area:infra` (foundation, tooling; Dev Fullstack). Use one sub-ticket with **both** areas (Dev Fullstack) only when the two parts are too small or too coupled to split.
- Within an area, split large work by layer: pure logic + tests → service or reader wiring → drawing or screen.
- Map every feature acceptance criterion to at least one sub-ticket ("covers feature AC2"). Nothing may fall between the cracks.
- Order with `Depends on #N`: reader output → what shows it. **App tickets do not depend on reader tickets**: the app builds against the fake board first (see below).
- **Fake-first for a new reading:** write the contract (the reader field or `Kinds` name, its values, what "unknown" looks like) in the reader ticket, the app ticket and the integration ticket. Then split three ways: reader ticket (`Reader` / templates, proven by golden frames a human adds first: name them in a `needs-human` note), app ticket (logic and drawing against `LiveAlert.fake` / the "Thử với số giả" page), and an **integration ticket**.
- **Integration ticket:** title "Show <feature> from the live reader", `Parent: #feature`, `Depends on #<app>` and `Depends on #<reader>`, labels `area:app` + `area:reader` (Dev Fullstack), same priority as the feature. Acceptance criteria: the real reading reaches `LiveAlert` through `DataProvider`; the fake board uses the same contract; unknown and stale readings show "?" and "Mất tín hiệu" as before. Skip it when the feature needs no new reading.

## Acceptance criteria rules

- Every criterion is **testable** and maps to at least one automated test (unit or golden), or is explicitly marked _(real device)_.
- Use concrete values. Write "Given cells [camera 300m, ai 500m] and a new no-overtaking sign at 200m, then the cells are [camera, ai, nopass]", not "orders signs correctly".
- Cover the error and empty paths named in the docs, for example: the bubble is gone for 3 s → the slot shows "Mất tín hiệu".
- Quote Vietnamese UI strings exactly as in the docs.
- 3–7 criteria. More than that means the ticket is too big.

## Sizing (sub-tickets)

- One PR, about one day of agent work, **≤ ~400 changed lines** excluding generated and lock files.
- Tooling (build script, test runner, scripts) is `type:chore` + `area:infra`.

## Labels

- Exactly one `type:*` and exactly one `priority:*`. p0 is a broken main or a wrong alert on the road; p1 a missing or lost alert; p2 normal; p3 nice to have. Sub-tickets inherit the parent's priority unless they block others (then raise it).
- `area:*` is set by the **Tech Lead**, never by BA.
- New tickets start at `status:triage` (BA). Sub-tickets are created without status, and the workflow sets `status:ready`. Agents never add `agent:*` or `needs-human`.

## Dependencies

One per line, exactly `Depends on #N`. Scripts parse this and only assign a ticket once every dependency is merged into `main` (`status:testing`, `status:done` or closed).
