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

## Parameters {#turbine-settings}

- `baseLevel` sets the level limit at a chamber pressure of 1 atm or less.
- `maxLevel` sets the level limit at a chamber pressure of 16 atm or more. Between 1 and 16 atm, the level limit changes linearly with the chamber pressure just before the jet fires.

## Examples {#recipe}

Place the script in `kubejs/startup_scripts/` and restart the game or server after editing it.

This example assumes that `tutorial:violet_air` (Violet Air) is already registered. At chamber pressures of 1, 8.5 and 16 atm, the level limits are 8.5, 10.25 and 12, respectively.

```js
CCBEvents.airtightTurbineHandler(event => {
    event.add('tutorial:violet_air', 8.5, 12)
})
```
