---
title: For Developers
description: KubeJS interfaces and modpack customization for Create Crafted Beginning.
---

# For Developers {#for-developers}

Customize recipes, gases and machine behavior with KubeJS.

## KubeJS {#kubejs}

- [Gas Registration](./kubejs/gas-registration.md)—create custom gases and set their appearance and equipment eligibility.
- [Gas Tags](./kubejs/gas-tags.md)—group gases under one tag so a recipe can accept any of them.

### Recipe Basics {#recipe-basics}

- [Gas Inputs and Outputs](./kubejs/gas-inputs-and-outputs.md)—use `CCBGas` to set input and output gases, their amounts, and pressure conditions for inputs.
- [Item Outputs](./kubejs/item-outputs.md)—set item counts and output chances with `CCBItem`.

### Machine Recipes {#machine-recipes}

Use `ServerEvents.recipes(...)` in `kubejs/server_scripts/` to define machine recipes. Run `/reload` after editing the script.

- [Gas Exchange Chamber](./kubejs/gas-exchange-chamber.md)—set up gas injection and extraction recipes for items or fluids.
- [Airtight Forging Press](./kubejs/forging-press.md)—use a required base and an optional additional ingredient, with a separately configured press head.
- [Airtight Reactor Kettle](./kubejs/reactor-kettle.md)—mix items, fluids and gases and set processing time and temperature conditions.
- [Airtight Fractionation Tower](./kubejs/fractionation-tower.md)—mix inputs and route fractionation or condensation products by layer.
- [Breeze Chamber Feeding](./kubejs/breeze-chamber.md)—set how feeding affects wind time, state and return items.
- [Breeze Chamber Gas Conversion](./kubejs/breeze-chamber-gas-conversion.md)—set energization recipes for gale state and dissipation recipes for ill state.
- [Breeze Cooler](./kubejs/breeze-cooler.md)—add cooling time with items or fluids.
- [Airflow Precipitation](./kubejs/airflow-precipitation.md)—use gale to extract products from batches of gas in an Airtight Basin.
- [Chilled Mixing](./kubejs/chilled-mixing.md)—mix items and fluids in a cooled basin.
- [Chilled Compacting](./kubejs/chilled-compacting.md)—compact items and fluids in a cooled basin.
- [Bulk Chilling](./kubejs/chilling.md)—process items in a chilled air current.

### Device Handlers {#device-handlers}

Except for Block Gas Injection and the Amethyst Capture Cage, register these handlers in `kubejs/startup_scripts/` and restart the game or server after editing them.

- [Pressure Profiles](./kubejs/pressure-profiles.md)—profile selection and fallback rules shared by gas release effects and Airtight Cannon balloons.
- [Block Gas Injection](./kubejs/block-gas-injection.md)—set how the Gas Exchange Chamber changes placed blocks in `kubejs/server_scripts/`. Run `/reload` to apply changes.
- [Airtight Engine](./kubejs/airtight-engine.md)—set a work factor and fuel level limit for a gas.
- [Tesla Turbine](./kubejs/tesla-turbine.md)—set how a gas's level limit changes with nozzle chamber pressure.
- [Thermoregulator](./kubejs/thermoregulator.md)—set how much heat or cold a block contributes.
- [Airtight Extend Arm](./kubejs/airtight-extend-arm.md)—configure gas consumption, interaction range bonuses, and attack knockback for each gas.
- [Airtight Armor](./kubejs/airtight-armor.md)—configure gas consumption by piece, elytra boost, and effect protection.
- [Airtight Handheld Drill](./kubejs/airtight-handheld-drill.md)—configure bonus damage, gas consumption, hit effects, and tooltip additions for each gas.
- [Upgrade Materials](./kubejs/upgrade-materials.md)—look up or change the materials needed for Airtight Armor and Airtight Handheld Drill upgrades.
- [Airtight Cannon](./kubejs/airtight-cannon.md)—configure wind charge damage, gas consumption, appearance, and effects per gas.
- [Cannon Balloon Effects](./kubejs/cannon-balloon-effects.md)—set balloon trails and burst effects by ambient pressure.
- [Weather Flares](./kubejs/weather-flares.md)—choose flare types, limit where they work, or connect a custom weather system by dimension.
- [Gas Release Effects](./kubejs/gas-release.md)—configure release effects per gas and pressure profile, including [regulator pump exhaust](./kubejs/gas-release.md#regulator-pump-exhaust).
- [Atmospheric Intake and Pressure](./kubejs/atmosphere-provider.md)—set the gas available at open pipe ends and ambient pressure by location.
- [Amethyst Capture Cage](./kubejs/amethyst-capture-cage.md)—edit the capture list or set conditions for individual mobs in `kubejs/server_scripts/`. Run `/reload` to apply changes.
