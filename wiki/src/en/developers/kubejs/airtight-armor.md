---
title: Airtight Armor
description: "Airtight Armor KubeJS settings: set gas consumption by piece, elytra boost, and negative effect protection for each gas."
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

- With `add`, specify the gas cost multipliers for all four armor pieces, the rocket flight duration, and the negative effect protection callback.
- With `modify`, specify only the fields you want to change. All other settings keep their current values.

| Parameter              | Effect                                                                                                                            | Default for a gas without armor settings         |
|------------------------|-----------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------|
| `consumption`          | Gas cost multipliers for `helmet`, `chestplate`, `leggings`, and `boots`. Use finite, non-negative numbers; decimals are allowed. | 1 for each piece                                 |
| `elytraRocketDuration` | Vanilla rocket Flight Duration, an integer from 0 to 255. Zero disables powered boosts for this gas but still allows gliding.     | 1                                                |
| `canCureEffect`        | Receives an incoming `MobEffectInstance`. Return `true` to allow the powered Negative Effect Protection Upgrade to block it.      | Blocks only harmful effects that milk can remove |

## Examples {#recipe}

```js
CCBEvents.airtightArmorsHandler(event => {
    // Set steam's flight duration to 2 and leave its other settings unchanged.
    event.modify('createcraftedbeginning:steam', {
        elytraRocketDuration: 2
    })
})
```
