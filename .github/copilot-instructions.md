# Automated PR Review Guide

## Conventional Comments

Format all review feedback using [Conventional Comments](https://conventionalcomments.org/):

```
**<label> [decorations]:** <subject>

[optional discussion]
```

The subject must be a single short sentence. Put any additional context or explanation in the discussion block below.

### Labels

- `issue` — a specific problem that must be addressed
- `question` — a possible problem where it's unclear whether it applies; use instead of `issue` when unsure
- `suggestion` — a proposed improvement; be explicit about what to change and why it's better
- `todo` — a small, necessary change (trivial but required)
- `chore` — a simple task that a common process requires before merging; link the process if possible
- `typo` — a misspelling that needs correcting
- `quibble` — a trivial style or preference request; non-blocking by nature. Always use `quibble` instead of `nitpick`.
- `polish` — an improvement to quality where nothing is technically wrong
- `thought` — an idea that came up while reviewing; non-blocking by nature
- `note` — always non-blocking; highlights something the reader should be aware of

### Decorations

Most comments stay unmarked. Use decorations only at the ends of the scale:

- `(blocking)` — really important; must be resolved before merging
- `(non-blocking)` — rather optional; the author may ignore it
- `(if-minor)` — resolve only if the change turns out to be small/trivial

### Examples

```
**issue (blocking):** `syncResult` can be null here if the worker is cancelled mid-sync.

The `SyncManager` checks for cancellation after `syncResult` is assigned, but the null path
is never handled. Add a null check or restructure the cancellation guard.
```

```
**suggestion:** Extract the retry logic into a separate function for testability.
```

```
**quibble:** `tmp` → `tempFile` for clarity.
```
