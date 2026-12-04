---
title: Airtight Engine
description: "Airtight Engine KubeJS fuel settings: set a work factor and fuel level limit for each gas."
editLink: false
---

# Airtight Engine {#airtight-engine}

**Syntax:** `event.add(gas, workFactor, maxLevel)` in `CCBEvents.airtightEngineHandler(...)`.

::: info Usage
An Airtight Assembly Driver consumes gas from its tank and delivers power through Airtight Engines.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- Each gas can have only one set of [fuel settings](#fuel-settings). Supply pressure does not change those settings.
- The driver consumes only gases with registered fuel settings.

## Fuel settings {#fuel-settings}

- `workFactor` sets the fuel's work factor. A higher factor reduces the gas needed to sustain the same level. Pass a number greater than 0 and at most 32. Decimal values are allowed.
- `maxLevel` sets the fuel level limit. Pass an integer from 1 to 8.

Both parameters are required. The lower of the fuel level limit and the current wind charging level determines the gas intake limit.

## Examples {#recipe}

Place the script in `kubejs/startup_scripts/` and restart the game or server after editing it.

This example assumes that `tutorial:violet_air` (Violet Air) is already registered. Violet Air has a work factor of 1.5 and a fuel level limit of 6.

```js
CCBEvents.airtightEngineHandler(event => {
    event.add('tutorial:violet_air', 1.5, 6)
})
```
