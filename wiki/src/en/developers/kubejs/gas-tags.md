---
title: Gas Tags
description: Group custom and existing gases under one tag and use it as a recipe input.
editLink: false
---

# Gas Tags {#gas-tags}

::: info Usage
Let a single recipe accept several gases.
:::

## Add tags during registration {#tag-on-registration}

- Leave off `#` when adding a tag.
- To add a gas to several tags, pass an array of tag IDs to `.tag(...)`.

## Tag existing gases {#gas-tag-example}

```js
ServerEvents.tags('createcraftedbeginning:gas', event => {
    event.add('tutorial:industrial_air', 'createcraftedbeginning:natural_air')
    event.add('tutorial:industrial_air', 'createcraftedbeginning:ultrawarm_air')
})
```

## Use the tag as a recipe input {#recipe-input}

- Prefix the tag ID with `#` when using it as a [recipe gas ingredient](./gas-inputs-and-outputs.md).

```js
// Accepts 50 GU of Ultrawarm Air or Natural Air
CCBGas.of('#tutorial:industrial_air', 50)
```
