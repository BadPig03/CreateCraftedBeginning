---
title: Airtight Handheld Drill
description: "Airtight Handheld Drill KubeJS settings: configure bonus damage, gas consumption, on-hit effects, and tooltip additions per gas."
editLink: false
---

# Airtight Handheld Drill {#airtight-handheld-drill}

**Syntax:** `event.add(gas, settings)` or `event.modify(gas, changes)` in `CCBEvents.airtightDrillHandler(...)`.

::: info Usage
The Airtight Handheld Drill uses gas from canisters to mine blocks and attack entities.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- `add` registers one [parameter set](#drill-settings) per gas; `modify` edits that set.
- Only gases enabled for equipment can power the drill.

To look up or change the items required to install upgrades, see [Upgrade Materials](./upgrade-materials.md).

## Parameters {#drill-settings}

- `add` requires both numeric parameters. The [callbacks](#callbacks) are optional.
- `modify` requires at least one numeric parameter. Omitted values and existing callbacks stay unchanged.

| Parameter | Effect | Accepted values | If the gas has no registered drill settings |
| --- | --- | --- | --- |
| `damageBonus` | Adds to the base damage of 1 | An integer in $[0, 2147483646]$ | 0 |
| `consumptionMultiplier` | Scales the base gas cost for mining and attacking | A non-negative number; decimals are allowed | 1 |

## Callbacks {#callbacks}

- `onHit(target, player, level)` runs on the server after the target takes damage and the gas cost for that hit is settled. The default critical-hit particles still play.
- `appendTooltip(drill, context, tooltip, flag)` adds item text for the displayed gas. Use `tooltip.add(...)` to append text after the standard gas cost and damage lines.

## Examples {#recipe}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightDrillHandler(event => {
    // Violet Air: +3 damage, 75% gas cost, and 4 seconds of fire on hit.
    event.add('tutorial:violet_air', {
        damageBonus: 3,
        consumptionMultiplier: 0.75,
        onHit: (target, player, level) => {
            target.igniteForSeconds(4)
        }
    })

    // Set Ultrawarm Air's cost multiplier to 0.6; keep its damage bonus and ignition effect.
    event.modify('createcraftedbeginning:ultrawarm_air', {
        consumptionMultiplier: 0.6
    })
})
```
