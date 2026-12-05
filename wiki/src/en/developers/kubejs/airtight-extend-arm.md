---
title: Airtight Extend Arm
description: "Airtight Extend Arm KubeJS settings: set gas consumption, interaction range bonuses, and attack knockback for each gas."
editLink: false
---

# Airtight Extend Arm {#airtight-extend-arm}

**Syntax:** `event.add(gas, settings)` or `event.modify(gas, changes)` in `CCBEvents.airtightArmHandler(...)`.

::: info Usage
A gas-powered Airtight Extend Arm lets its holder interact with blocks and entities farther away and apply more knockback when attacking.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- `add` registers one [parameter set](#arm-settings) per gas; `modify` edits that set.
- Only gases enabled for equipment can power the arm.

## Parameters {#arm-settings}

- All four parameters accept non-negative numbers, including decimals.
- `add` requires all four parameters.
- `modify` requires at least one parameter. Omitted parameters keep their current values.

| Parameter | Effect | Value if the gas has no registered arm settings |
| --- | --- | --- |
| `consumptionMultiplier` | Multiplier on the base gas cost | 1 |
| `blockRangeBonus` | Extra block interaction range | 2 blocks |
| `entityRangeBonus` | Extra entity interaction range | 2 blocks |
| `knockbackBonus` | Bonus to the attack knockback attribute | 0.5 |

## Examples {#recipe}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightArmHandler(event => {
    // Violet Air: 80% of the base gas cost and +0.5 attack knockback.
    // Block interaction range +2 blocks; entity interaction range +1 block.
    event.add('tutorial:violet_air', {
        consumptionMultiplier: 0.8,
        blockRangeBonus: 2,
        entityRangeBonus: 1,
        knockbackBonus: 0.5
    })

    // Set only Natural Air's block interaction range bonus to 4 blocks.
    event.modify('createcraftedbeginning:natural_air', { blockRangeBonus: 4 })
})
```
