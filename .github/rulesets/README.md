# Branch ruleset

Cardroid has one long-lived branch, `main`. Every change (factory or human) lands through a pull request into `main`, and there is no separate release branch: what is on `main` is the product. Releases are tagged by hand (`v1.0.1`, …) with the signed APK attached.

| File        | Branch | Rules                                                                                                                                                               |
| ----------- | ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `main.json` | `main` | No deletion, no force push, PR required (0 approvals), required checks `ci-gate` + `tech-lead-review` (branch need not be up to date), repository admins may bypass |

The repository is public, so rulesets work on the Free plan. Apply once:

```bash
gh api -X POST repos/minhhoang2608/cardroid/rulesets --input .github/rulesets/main.json
```

`tech-lead-review` is the commit status the Tech Lead workflow sets on factory PRs. A pull request you open yourself never gets it, so as an admin you merge your own PRs with the bypass (after `ci-gate` is green).
