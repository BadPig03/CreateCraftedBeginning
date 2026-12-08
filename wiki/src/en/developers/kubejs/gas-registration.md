---
title: Gas Registration
description: Register a gas with KubeJS and set its name, icon and equipment eligibility.
editLink: false
---

# Gas Registration {#gas-registration}

**Syntax:** `event.create(gasId)` in `StartupEvents.registry('createcraftedbeginning:gas', ...)`

::: info Usage
Register custom gases.
:::

**Features:**

- Each gas has a unique `namespace:path` ID.
- Set `.usableInEquipment(true)` to let a gas power Airtight Armor, the Handheld Drill and the Extend Arm. The default is `false`.
- <span id="gas-tags"></span><span id="gas-tag-example"></span>To let a recipe accept several gases, see [Gas Tags](./gas-tags.md).

## Name and Appearance {#gas-settings}

- `.displayName(name)` sets the default display name.
- `.translationKey(key)` uses the format `gas.namespace.path`.
- `.tint(color)` sets the icon color. Use an integer in $[\mathtt{0x000000}, \mathtt{0xFFFFFF}]$. The default is `0xFFFFFF` (white).
- `.alpha(opacity)` sets the opacity. Use an integer in $[0, 255]$: 0 is transparent and 255 is opaque. The default is `255`.
- `.defaultTexture()` selects the default icon, `createcraftedbeginning:gas/icon`.
- `.texture(spriteId)` selects an icon by its sprite ID in the texture atlas.

## Examples {#examples}

### Register Violet Air {#violet-air}

```js
StartupEvents.registry('createcraftedbeginning:gas', event => {
    // Violet Air: tint the default icon violet
    event.create('tutorial:violet_air')
        .translationKey('gas.tutorial.violet_air')
        .displayName('Violet Air')
        .tint(0xA070E8)
        .alpha(220)
})
```
