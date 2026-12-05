---
title: Airtight Armor
description: "Airtight Armor KubeJS settings: set gas consumption by piece, elytra boost, and effect protection for each gas."
editLink: false
---

# Airtight Armor {#airtight-armor}

**Syntax:** `event.add(gas, settings)` or `event.modify(gas, changes)` in `CCBEvents.airtightArmorsHandler(...)`.

::: info Usage
With the matching upgrades enabled and a gas supply, the Airtight Helmet can block status effects and the Airtight Chestplate can boost you while gliding.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- `add` registers one [parameter set](#armor-settings) per gas; `modify` edits that set.
- Only gases enabled for equipment can power the armor.

To look up or change the items required to install upgrades, see [Upgrade Materials](./upgrade-materials.md).

## Parameters {#armor-settings}

- All four gas cost multipliers and the elytra boost multiplier must be finite, non-negative numbers. Decimals are allowed.
- `add` requires all four gas cost multipliers, the boost multiplier, and the protection callback.
- `modify` requires at least one multiplier or the callback. Omitted settings keep their current values.

| Parameter | Effect | If the gas has no registered armor settings |
| --- | --- | --- |
| `consumption` | Base gas cost multipliers for `helmet`, `chestplate`, `leggings`, and `boots` | 1 for each piece |
| `elytraBoostMultiplier` | Scales the speed gained per boost | 0.5 |
| `canCureEffect` | Receives the incoming `MobEffectInstance`. Returning `true` lets the helmet block it if the protection upgrade is enabled and enough gas is available. | Blocks only harmful effects that milk can remove |

## Examples {#recipe}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightArmorsHandler(event => {
    // Violet Air: helmet and boots use 80% and 90% of their base costs.
    // Boost multiplier 1.2; helmet protection covers non-beneficial effects.
    event.add('tutorial:violet_air', {
        consumption: {
            helmet: 0.8,
            chestplate: 1,
            leggings: 1,
            boots: 0.9
        },
        elytraBoostMultiplier: 1.2,
        canCureEffect: effect => !effect.getEffect().value().isBeneficial()
    })

    // Set only Natural Air's helmet gas cost multiplier to 0.8.
    event.modify('createcraftedbeginning:natural_air', {
        consumption: { helmet: 0.8 }
    })
})
```
