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

## Parameters {#fuel-settings}

- `add` requires both `workFactor` and `maxLevel`.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `workFactor` | A higher work factor reduces the gas needed to sustain the same level. | $(0, 32]$; decimals are allowed |
| `maxLevel` | Fuel level limit | An integer in $[1, 8]$ |

## Examples {#recipe}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightEngineHandler(event => {
    // Violet Air has a work factor of 1.5 and a fuel level limit of 6.
    event.add('tutorial:violet_air', 1.5, 6)
})
```
