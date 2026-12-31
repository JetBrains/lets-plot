# Knowledge base for coding agents

Agents write this knowledge base (KB) for agents. Lets-Plot maintainers confirm its rules.

Only maintainers' agents may change `AGENTS.md` and `devdocs/agents/`. They follow the
[KB keeper](roles/kb-keeper.md) role.
Contributors' agents can suggest a KB change in the pull request description.

The KB helps an agent change Lets-Plot and keep its architecture, design, API conventions and closeness to
ggplot2. It grows from the issues and pull requests that we handle.

## Structure

| Folder | Content |
|---|---|
| `api/` | Conventions of the public API |
| `architecture/` | Boundaries, shared code and traps, one page for each subsystem |
| `ggplot2/` | Differences between Lets-Plot and ggplot2, and whether they are intended |
| `roles/` | Roles for maintainers' agents |

- Each rule should have one home. Other pages should link to it.
- `AGENTS.md` should link to each page. Agents often miss pages that have no link.
- Add a page or a folder only when you have content for it.

## What to write

- Add an entry only if it helps with a different task.
  The behavior of one stat or geom belongs in a unit test.
- Write what the code does not show: rules, reasons, traps and intended differences.
- Do not write summaries of the code.
- Give the source path for each fact about the code.
- Give the ggplot2 version that you compared with. You do not have to update it for each ggplot2 release.

## Rules and facts

- **"Must"** marks a rule that a maintainer confirmed.
- **"Should"** marks a preference. If you do not follow it, give the user the reason.
- A **fact** has no "must" or "should". Check a fact before you add it.
- Only a maintainer can confirm a rule. Do not write "must" for a rule that a maintainer did not confirm.
- **"Not decided, to be discussed"** marks an open question. Do not choose an answer. Ask the user.

## Language

You should write the KB and `AGENTS.md` in simplified English. The style uses the principles of Simplified
Technical English (ASD-STE100), but not its restricted dictionary.

- Write short sentences.
- Use the active voice.
- Give one instruction in each sentence.
- Use one term for each thing. Add the term to the [glossary](glossary.md) if its meaning is not obvious.
- Use the normal Lets-Plot and ggplot2 terms.

Example:

- Do not write: "Care should be taken that names proposed in issues aren't simply carried over."
- Write: "Do not copy a parameter name from an issue. Compare it with ggplot2 first."
