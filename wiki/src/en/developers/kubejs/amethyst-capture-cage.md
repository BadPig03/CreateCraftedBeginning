---
title: Amethyst Capture Cage
description: "Amethyst Capture Cage KubeJS settings: edit the capture list by entity type or set conditions for individual mobs."
editLink: false
---

# Amethyst Capture Cage {#amethyst-capture-cage}

**Syntax:** `event.setRule(entityId, predicate)` in `CCBEvents.amethystCaptureCage(...)`.

::: info Usage
Use an empty cage on an eligible mob to capture it immediately.
:::

**Features:**

- Edit the `createcraftedbeginning:amethyst_cage_capturable` entity type tag to add or remove mob types from the [capture list](#defaults).
- Use `setRule` to check individual mobs. For that type, the script replaces the tag and default size checks. Pet ownership, leash, and riding restrictions still apply.
- These rules apply only to mob capture. You can move items into or out of a cage in your inventory or after placing it in the world. A held cage cannot collect dropped items. Releasing cage contents does not check capture rules.

## Parameters {#rules}

- If several `setRule` calls target the same type, the last one applies.

| Parameter | Accepted values |
| --- | --- |
| `entityId` | A registered entity type ID, such as `minecraft:slime` |
| `predicate` | A callback that receives the target mob. Return `true` to allow capture or `false` to deny it. |

## Default capture list {#defaults}

- The cage cannot capture another player’s pet, a leashed mob, a rider, or a mob carrying a passenger.

| Capture condition | Mobs |
| --- | --- |
| No additional conditions | Allay, armadillo, axolotl, bat, bee, cat, chicken, fox, frog, ocelot, parrot, rabbit, cod, pufferfish, salmon, tadpole, tropical fish, endermite, silverfish, shulker |
| Small only | Slime, magma cube |

## Examples {#recipe}

```js
ServerEvents.tags('entity_type', event => {
    // Add cave spiders to the capture list
    event.add('createcraftedbeginning:amethyst_cage_capturable', 'minecraft:cave_spider')
})

CCBEvents.amethystCaptureCage(event => {
    // Allow small and medium slimes
    event.setRule('minecraft:slime', slime => {
        const size = slime.getSize()
        return size === 1 || size === 2
    })
})
```
