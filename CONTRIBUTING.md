# Contributing

This repository is the Business Cockpit adapter for Operaton. It is an extension of VanillaBP
Version 2 and runs in the workflow application, on Spring Boot and on Quarkus. It tells the cockpit
server about the user tasks and workflows it sees. How to use it is in the
[wiki](https://github.com/vanillabp/business-cockpit-operaton-adapter/wiki). This file is for
somebody who changes the code.

Nearly all of the code is made from the
[Business Cockpit adapter for Camunda 7](https://github.com/vanillabp/business-cockpit-camunda7-adapter)
by a script. Read [Following the Camunda 7 extension](#following-the-camunda-7-extension) before you
change a line which came from there.

## From a bug to a pull request

Found a bug? You can hand it to a coding agent.

1. Clone [`development-workspace`](https://github.com/vanillabp/development-workspace) with
   `git clone --recurse-submodules`. It holds the VanillaBP repositories side by side. Its
   `.claude/skills` folder holds the skills Claude Code reads when it starts at the root of the
   workspace.
2. Start your coding agent at the root of the workspace and describe the bug: what you did, what
   you expected and what happened instead.
3. The agent builds a scenario which reproduces the bug, looks for the cause and fixes it. If the
   cause is in code which came from the Camunda 7 extension, the fix goes there first. Then it
   pushes a branch to your fork and opens a pull request from there.
4. The VanillaBP team reviews the pull request and merges it.

You need a GitHub account, the GitHub CLI logged in with `gh auth login`, a fork of the repository
you change (the agent can create it with `gh repo fork`), and Java 21 and Maven for the build. The
submodules are cloned over SSH. If GitHub has no SSH key of yours, run
`git config --global url."https://github.com/".insteadOf "git@github.com:"` before you clone.

## Before you change the code

Read [`README.md`](./README.md) first. It says what each module holds and how to build.
[`DECISIONS.md`](./DECISIONS.md) holds the decisions several places rely on. Its first entry says
that the decisions of the Camunda 7 extension hold here too. Read both logs before you change
behaviour, and ask before a change makes one of their entries untrue.
[`AGENTS.md`](./AGENTS.md) holds the rules a change follows, in the form an agent reads.

## Snapshots

The build reads the platform, the cockpit and the Operaton adapter from the snapshot repository of
Maven Central, which needs no login.

The module `migration-tests` runs the Camunda 7 adapter next to this extension, once on Spring Boot
and once on Quarkus. Its snapshots are in the same repository, so that module and the sync script
need no login either.

The workflows publish the same snapshots to GitHub Packages of this repository as well, with the
profile `publish-snapshots` of the root POM, and only where the Actions variable `VANILLABP_PUBLISH`
is `true`. The vanillabp organization sets it, a fork does not have it. Once the organization sets
the Actions variable `VANILLABP_SNAPSHOTS_FROM` to `github-packages`, the workflows also read the
snapshots of the other VanillaBP repositories from there, so the rate limit of Maven Central does
not stop them. `.github/maven/settings.xml` says how, and every Maven call of a workflow names it.
On your own machine nothing changes.

## Following the Camunda 7 extension

The branch `generated` holds what `bin/sync-from-camunda7.sh` makes from one commit of the Camunda 7
extension, and nothing else. Its commits are named `generated from BC C7 <full sha>`. `main` merges
`generated`. Decision 3 says why.

To bring a newer state of the Camunda 7 extension over:

1. Read the log of the Camunda 7 extension since the commit named by the newest commit on
   `generated`. Read its `DECISIONS.md` as well. A new entry there may need one here (decision 1).
2. Run the script with the commit you want, from a checkout of this repository. It takes a
   few minutes:

   ```bash
   bin/sync-from-camunda7.sh <commit of business-cockpit-camunda7-adapter>
   ```

   It commits to the local branch `generated` and does not push. If nothing changed, it says so.

3. Look at the diff of `generated` against its previous commit. Search it for what the recipes
   cannot judge:

   - `Camunda` or `camunda` which is left in a string, a message or a comment, and which means the
     engine of this extension;
   - a raw namespace read (`getAttributeValueNs`, `attributeNS`) or a `getCamunda...` call. The
     Operaton adapter reads both BPMN namespaces (its decision 2). The extension has none today, and
     a new one has to read both namespaces too;
   - a new call to the engine whose answer may differ in Operaton. Run the tests to find those.
     A place found that way gets a rule in the recipe `WhereOperatonAnswersDifferently`, so
     `generated` stays buildable.
4. Push `generated`, merge it into a branch from `main`, build with `mvn install`, and open a pull
   request.

The workflow `sync-from-camunda7.yaml` runs steps 2 and 4 every night with `main` of the Camunda 7
extension. Steps 1 and 3 are still yours, on the pull request it opens.

- The workflow has no schedule of its own. The nightly scheduler of
  [vanillabp/ops](https://github.com/vanillabp/ops) starts it, together with the other nightly
  workflows of the organization and in a fixed order. GitHub started schedule triggers hours late,
  so the scheduler does it instead. You can also start the workflow by hand, with any commit or tag
  of the Camunda 7 extension as its input `camunda7-ref`.
- When nothing changed in the Camunda 7 extension, the run ends without a pull request.
- Two runs never overlap. The workflow has a concurrency group of its own, because both would push
  to `generated`.
- A pull request which the workflow token opens starts no checks. So the workflow opens it with a
  token of the GitHub App `vanillabp-ops` where the repository has one, else with the secret
  `SYNC_TOKEN`. Both are optional. Without them it uses the workflow token, and a maintainer starts
  the checks of the pull request by hand.

A rule of the recipe is changed in `rewrite/vanillabp-operaton.yml` on `main`. Then run the script
again with the same commit. The new `generated` shows exactly what the rule changed. The script
copies the recipe and `bin/write-type-renames.sh` into `generated`, so `generated` shows how it was
made. The script itself lives on `main` only.

The type renames between the two marker lines of the recipe are written by
`bin/write-type-renames.sh`, one per class whose name holds `Camunda7`. Do not edit them by hand.
The classes of the Operaton adapter which the extension uses are renamed by the text rules of the
recipe. The Operaton adapter names its classes the same way, `Camunda7EngineFacts` becomes
`OperatonEngineFacts`, so the text rule is enough. If the Operaton adapter ever names a class
differently, the build of `generated` breaks at the import, and the recipe gets a rule for it.

## Building and testing

```bash
mvn spotless:apply
mvn install
```

Run `install`, not `install verify`. `install` already runs every phase of `verify`. Naming both
runs two lifecycles per module and reports every compiler warning twice. It has to be `install`,
because the Quarkus tests load the modules of this repository from the local Maven repository.

Nothing needs Docker. The Operaton engine runs embedded, on an in-memory database.

`mvn dependency:tree` shows no artifact of `org.camunda.bpm` outside `migration-tests`. If one
shows up, a dependency brings Camunda 7 along, and the tests of that module may run against the
wrong engine.
