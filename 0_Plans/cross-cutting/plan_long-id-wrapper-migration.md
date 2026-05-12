# Plan: migrate primitive ID types to Long

## Goal
Make application identifiers consistently use `Long` instead of primitive `long`.

## Scope
- Update public contracts in `persistence-contracts` and `service-contracts`.
- Update implementations in `persistence`, `services`, and `webapp` to match contract signatures.
- Update model/helper/test declarations where variables or parameters represent entity IDs.
- Leave non-ID numeric values as primitives when they are counters, pagination values, durations, or booleans.

## Verification
- Run targeted Maven tests for affected modules.
- If targeted tests pass, run the full test suite if time permits.
