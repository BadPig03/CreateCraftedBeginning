---
title: Tesla Turbine
description: "Tesla Turbine KubeJS settings: set a base level and maximum level for each gas."
editLink: false
---

# Tesla Turbine {#tesla-turbine}

**Syntax:** `event.add(gas, baseLevel, maxLevel)` in `CCBEvents.airtightTurbineHandler(...)`.

::: info Usage
A Tesla Turbine uses gas jets from its nozzles to spin the rotors and deliver power.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- Each gas can have only one set of [parameters](#turbine-settings).
- At intake, the nozzle accepts only gases with registered parameters and stores them in its chamber. The nozzle emits a jet only when the chamber pressure is above the ambient pressure.

## Parameters {#turbine-settings}

- `add` requires both `baseLevel` and `maxLevel`.
- Between 1 and 16 atm, the level limit changes linearly between the two settings.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `baseLevel` | Level limit at a chamber pressure of 1 atm or less | $(0, \mathtt{maxLevel}]$; decimals are allowed |
| `maxLevel` | Level limit at a chamber pressure of 16 atm or more | $[\mathtt{baseLevel}, 16]$; decimals are allowed |

## Examples {#recipe}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightTurbineHandler(event => {
    // At 1, 8.5 and 16 atm, Violet Air has level limits of 8.5, 10.25 and 12, respectively.
    event.add('tutorial:violet_air', 8.5, 12)
})
```
