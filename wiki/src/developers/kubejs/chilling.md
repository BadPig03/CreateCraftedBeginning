---
title: 批量冰镇
description: 批量冰镇KubeJS配方：物品原料、物品标签与概率产物示例。
editLink: false
---

# 批量冰镇 {#chilling}

**语法：** `chilling(outputs[], input)`

::: info 用途
鼓风机的气流经过处于冷却状态的旋风人冷却室时，可批量冰镇气流中的物品。
:::

**功能：**

- 输入为1项物品原料。
- 输出为1~12项物品。
- 支持[概率物品产物](./item-outputs.md#chance)。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1石头类原料→1圆石
    ccb.chilling([
        'minecraft:cobblestone'
    ], Ingredient.of('#c:stones'))
        .id('tutorial:chilling_stone')

    // 1黏土块→2雪球(每个50%概率)+1黏土球
    ccb.chilling([
        CCBItem.of('minecraft:snowball', 2).withChance(0.5),
        'minecraft:clay_ball'
    ], 'minecraft:clay')
        .id('tutorial:chilling_clay')
})
```
