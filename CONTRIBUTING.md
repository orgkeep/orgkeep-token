# Contributing to the Orgkeep token library

Thank you for your interest in Orgkeep. It is a personal project, maintained in spare time: a review can take a few
days.

## Before you start

- **Small changes** (a typo, the docs, an obvious bug): open a pull request directly.
- **Larger changes** (a new module, a new counter store, a change of the public API): open an issue first, in
  [orgkeep/orgkeep](https://github.com/orgkeep/orgkeep/issues), to agree on the approach before you spend time on it.
- **Security vulnerabilities**: never in a public issue. Use *Report a vulnerability* in the *Security* tab of
  [orgkeep](https://github.com/orgkeep/orgkeep/security/advisories/new), which keeps the report private
  (see its [SECURITY.md](https://github.com/orgkeep/orgkeep/blob/main/SECURITY.md)).

## Sign off your commits (DCO)

Orgkeep uses the [Developer Certificate of Origin](https://developercertificate.org) (DCO) instead of a contributor
license agreement. By signing off a commit, you certify that you wrote it, or that you have the right to submit it
under the license of the project.

Sign off each commit with `-s`:

```
git commit -s -m "Read the quota of a pool written as a decimal"
```

Git adds a line with the name and email of your Git configuration, which must match the author of the commit:

```
Signed-off-by: Jane Doe <jane@example.com>
```

A check fails on the pull request if a commit is not signed off. To fix the last commit, `git commit --amend -s`; for
all the commits of your branch, `git rebase --signoff main`, then push your branch again with `--force-with-lease`.

Contributions are licensed under the [Apache License 2.0](LICENSE), like the rest of the project (section 5 of the
license).

## Pull requests

- One change per pull request, on a branch created from `main`; bring `main` in with a rebase, not a merge. Pull
  requests are merged with "Rebase and merge": each commit stays in the history, so each one must make sense on its
  own.
- The build and its tests pass: `mvn verify` at the root. The library targets Java 17 (`maven.compiler.release`), so
  no Java 18+ API or syntax; CI runs the tests on Java 17, 21 and 25.
- Follow the style of the surrounding code. Comments and Javadoc are in English.
- A commit message starts with a short summary line, followed by why the change is needed when it is not obvious.
- No IDE files or build output in the commits.

## Where things go

- `orgkeep-token`: the core, plain Java with no dependency. It reads claims that the framework has already verified
  and never parses a raw token.
- One module per framework integration (Spring, Quarkus). The framework is in `provided` scope: the application brings
  its own version.
