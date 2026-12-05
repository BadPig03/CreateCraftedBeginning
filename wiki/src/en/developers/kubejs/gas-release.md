---
title: Gas Release Effects
description: "Gas release KubeJS settings: configure release effects, trigger amounts, and cooldowns per gas and pressure profile."
editLink: false
---

# Gas Release Effects {#gas-release}

**Syntax:** `event.add(gas, settings)` in `CCBEvents.gasReleaseHandler(...)`.

::: info Usage
Gas released into the environment can extinguish creatures in range or apply status effects to them.
:::

**Features:**

- Use a specific registered gas ID for `gas`.
- For each gas and [pressure profile](./pressure-profiles.md), register at most one set of [parameters](#release-settings). The source pressure at release determines [profile selection and fallback](./pressure-profiles.md#profile-selection).
- The callback runs when the [trigger conditions](#effect-trigger) are met. Gas still vents if no effect matches.

## Parameters {#release-settings}

- `settings` requires the [callback](#callbacks) `apply(context)`. All other settings are optional.

| Parameter | Effect | Accepted values | Default |
| --- | --- | --- | --- |
| `profileId` | Selects the pressure profile for these effects | A [pressure profile ID](./pressure-profiles.md#built-in-profiles) | Normal |
| `amountPerEffectGU` | Gas needed per trigger | An integer in $[1, 9007199254740991]$, in GU | 1,000 GU |
| `cooldownTicks` | Minimum interval between triggers at the same continuous release point | An integer in $[1, 2147483647]$, in ticks | 1 tick |
| `showOutline` | Whether the effect area outline may be shown | `true` or `false` | `true` |

## Trigger Conditions {#effect-trigger}

- For continuous releases, the total starts over if the gas type, its components, or the source pressure profile changes.
- Triggers skipped during cooldown do not run later.

| Release type | When `apply` runs | Cooldown |
| --- | --- | --- |
| One-time release (e.g. manually venting a Gas Canister) | Once if the amount vented in that release reaches `amountPerEffectGU` | No cooldown |
| Continuous release (e.g. [regulator pump exhaust](#regulator-pump-exhaust)) | When the total at one release point reaches `amountPerEffectGU` and the cooldown has ended | At least `cooldownTicks` between triggers; at most once per tick |

## Regulator Pump Exhaust {#regulator-pump-exhaust}

- Both types of exhaust report the same [release cause](#release-causes), `ATMOSPHERIC_OUTLET`, but track gas amounts and cooldowns separately.

| Exhaust type | When it occurs | Effect area | `context.mode().name()` |
| --- | --- | --- | --- |
| Forward exhaust | The pump sends gas to an open pipe end | Outward from the opening | `DIRECTIONAL` |
| Pressure relief | Outlet-side pressure exceeds the relief threshold | Around the pump | `RADIAL` |

## Callbacks {#callbacks}

- In `apply(context)`, use `context.findEntities(type)` to find entities of that type in the effect area.
- To filter the results, use `context.findEntities(type, predicate)`.
- The query area moves and rotates with the `Sable` physical structure.

| Method | Return value |
| --- | --- |
| `context.level()` | World where the release occurs |
| `context.gas()` | Copy of the gas stack released |
| `context.gasAmount()` | Amount vented in this release, in GU; excludes previously accumulated gas |
| `context.sourcePos()` | Position of the release source |
| `context.effectPos()` | Position where the effect applies |
| `context.direction()` | Release direction; empty if the release has no direction |
| `context.sourcePressurePa()` | Source pressure in Pa; empty if unknown |
| `context.atmosphericPressurePa()` | Ambient pressure at the effect position, in Pa |
| `context.pressureDeltaPa()` | Source pressure minus ambient pressure, in Pa, with a minimum of 0; empty if the source pressure is unknown |

### Release Causes {#release-causes}

Use `context.cause().name()` to tell these releases apart:

| Value | Release cause |
| --- | --- |
| `ATMOSPHERIC_OUTLET` | Exhaust into the atmosphere |
| `MANUAL_VENT` | Manual venting |
| `TANK_REMOVAL` | Removal of a gas storage component |
| `OVERFLOW` | Gas exceeds storage capacity |
| `RUPTURE` | A gas storage component or pipe ruptures |

## Examples {#recipe}

This example makes Violet Air (`tutorial:violet_air`) extinguish creatures in range. It assumes the gas is already registered.

```js
CCBEvents.gasReleaseHandler(event => {
    const livingEntity = Java.loadClass(
        'net.minecraft.world.entity.LivingEntity'
    )
    const extinguish = context => {
        if (context.level().isClientSide()) {
            return
        }

        context.findEntities(livingEntity).forEach(entity => {
            entity.clearFire()
        })
    }

    // Normal: use the default trigger amount and cooldown.
    event.add('tutorial:violet_air', { apply: extinguish })

    // High pressure: trigger at 250 GU; continuous releases have a 20-tick cooldown.
    event.add('tutorial:violet_air', {
        profileId: 'createcraftedbeginning:high_pressure',
        amountPerEffectGU: 250,
        cooldownTicks: 20,
        apply: extinguish
    })
})
```
