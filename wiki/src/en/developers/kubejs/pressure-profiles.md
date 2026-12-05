---
title: Pressure Profiles
description: Pressure profile IDs, starting pressures and fallback rules for device handlers.
editLink: false
---

# Pressure Profiles {#pressure-profiles}

Use pressure profile IDs to register different effects for the same gas at different pressures.

To set minimum or maximum pressure for a recipe, see [Gas Inputs and Outputs](./gas-inputs-and-outputs.md#pressure).

## Built-in profiles {#built-in-profiles}

| Profile       | Profile ID                             | Starting pressure |
|---------------|----------------------------------------|-------------------|
| Normal        | `createcraftedbeginning:normal`        | 0 atm             |
| High pressure | `createcraftedbeginning:high_pressure` | 10 atm            |

## Profile selection and fallback {#profile-selection}

- The current profile is the one with the highest starting pressure that does not exceed the actual pressure.
- When looking up a gas handler, the current profile takes priority. If it has no entry, the nearest configured lower profile is used.

## Examples {#examples}

- If only the normal profile is configured, its settings still apply at 10 atm or higher.
- If only the high-pressure profile is configured, its settings do not apply below 10 atm.
