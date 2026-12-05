---
title: 低温搅拌
description: 低温搅拌KubeJS配方：混合物品和流体，设置加工时间。
editLink: false
---

# 低温搅拌 {#chilled-mixing}

**语法：** `chilled_mixing(outputs[], inputs[])`

::: info 用途
工作盆下方的旋风人冷却室处于冷却状态时，动力搅拌器可低温加工盆内的物品和流体。
:::

**功能：**

- 输入和输出均可混合物品和流体，每侧至少1项。
- 输入最多64项物品和2项流体；输出最多4项物品和2项流体。
- `.processingTime(ticks)`设置基准加工时间，单位为tick，必须为正整数。省略时，沿用动力搅拌器的默认计时。
- 支持[概率物品产物](./item-outputs.md#chance)。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1黏土球+100mB水→1雪球
    ccb.chilled_mixing([
        'minecraft:snowball'
    ], [
        'minecraft:clay_ball',
        Fluid.of('minecraft:water', 100)
    ]).processingTime(120)
        .id('tutorial:chilled_snowball')

    // 1黏土块+100mB水→2黏土球(每个50%概率)+50mB水
    ccb.chilled_mixing([
        CCBItem.of('minecraft:clay_ball', 2).withChance(0.5),
        Fluid.of('minecraft:water', 50)
    ], [
        'minecraft:clay',
        Fluid.of('minecraft:water', 100)
    ]).id('tutorial:chilled_clay')
})
```
