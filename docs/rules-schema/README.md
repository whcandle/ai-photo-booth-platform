# Rules JSON Schema (v1)

This document defines a minimal unified `rules.json` structure for template runtime rules.

## Version

- `rulesSchemaVersion`: `1.0.0`
- Semantic versioning policy:
  - `PATCH`: documentation/default value fixes, no structure change
  - `MINOR`: backward-compatible field additions
  - `MAJOR`: incompatible structure/semantic changes

## Minimal unified step fields

Each step must use these fields:

- `capability` (string)
- `prefer` (string array)
- `timeoutMs` (integer, milliseconds)
- `hintParams` (object)

## Default values (v1 baseline)

- `timeoutMs`: `30000` (30 seconds) for all steps unless explicitly overridden.
- `hintParams`: default `{}` (or capability-specific defaults injected by runtime).
- `prefer`:
  - `segmentation`: default `["removebg", "rembg"]`
  - `img2img`: default `[]`
    - Meaning: do not force provider order in template rule; fall back to resolve priority chain (`request.prefer > merchant policy > global policy > provider_capability.priority`).

Top-level required fields:

- `rulesSchemaVersion`
- `steps`

## Backward compatibility (legacy templates)

Legacy `rules.json` without `rulesSchemaVersion` can be normalized to `1.0.0` at read time:

1. If `rulesSchemaVersion` is missing, treat as legacy input.
2. Convert legacy capability blocks into `steps[]`.
3. Fill defaults:
   - `timeoutMs: 30000`
   - `hintParams: {}`
   - `prefer`:
     - `segmentation`: `["removebg", "rembg"]`
     - `img2img`: `[]`
     - others: `[]` unless a capability-specific default is configured
4. Execute only normalized structure internally.

## Files in this directory

- `rules.schema.v1.json`: JSON Schema definition for `rules.json` v1.
- `rules.example.v1.json`: example rule file including `segmentation`, `img2img`, and `replaceClothes`.
