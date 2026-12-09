---
title: Cannon Balloon Effects
description: Set balloon trails and burst effects by the ambient pressure at the balloon's location.
editLink: false
---

# Cannon Balloon Effects {#cannon-balloon-effects}

**Syntax:** `event.addPressureEffects(gas, profileId, effects)` in `CCBEvents.airtightCannonHandler(...)`.

::: info Usage
Give balloons filled with the same gas different trails or burst effects depending on ambient pressure.
:::

## Parameters {#balloon-settings}

- Use at most one of `explode` and `afterExplode`.

| Parameter | Effect | Accepted values |
| --- | --- | --- |
| `gas` | Selects the gas used by the balloon | A specific registered gas ID |
| `profileId` | Selects the pressure profile for these effects | A [profile ID other than Normal](./pressure-profiles.md#built-in-profiles). Set Normal effects with the [Airtight Cannon’s `add`](./airtight-cannon.md#callbacks). |
| `effects` | Sets the trail and burst effects | Optional callbacks: `particles`, `explode`, or `afterExplode` |

## Profile selection and callbacks {#balloon-effects}

- The balloon uses ambient pressure at its location for [profile selection and fallback](./pressure-profiles.md#profile-selection).
- In a mixed balloon, the gas with the most GU determines the trail and burst effects. If amounts are tied, the first of the tied gases in the balloon takes precedence. Only that gas’s amount counts toward the burst multiplier.
- When a balloon bursts, `context.sourcePressurePa()` always returns 100,000 Pa.

## Examples {#balloon-example}

This example assumes that `tutorial:violet_air` (Violet Air) is already registered.

```js
CCBEvents.airtightCannonHandler(event => {
    const particleTypes = Java.loadClass('net.minecraft.core.particles.ParticleTypes')
    const highPressure = 'createcraftedbeginning:high_pressure'

    // In the high-pressure profile, Violet Air balloons leave an end rod trail and keep the default burst.
    event.addPressureEffects('tutorial:violet_air', highPressure, {
        particles: (level, pos, velocity) => {
            level.addParticle(
                particleTypes.END_ROD, pos.x(), pos.y(), pos.z(), 0, 0, 0
            )
        }
    })
})
```
