---
title: 低温压制
description: 低温压制KubeJS配方：物品、流体与概率产物示例。
editLink: false
---

# 低温压制 {#chilled-compacting}

**语法：** `chilled_compacting(outputs[], inputs[])`

::: info 用途
工作盆下方的旋风人冷却室处于冷却状态时，动力冲压机可低温压制盆内的物品和流体。
:::

**功能：**

- 输入和输出均可混合物品和流体，每侧至少1项。
- 输入最多64项物品和2项流体；输出最多4项物品和2项流体。
- 支持[概率物品产物](./item-outputs.md#chance)。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 2黏土球+50mB水→1黏土块
    ccb.chilled_compacting([
        'minecraft:clay'
    ], [
        'minecraft:clay_ball',
        'minecraft:clay_ball',
        Fluid.of('minecraft:water', 50)
    ]).id('tutorial:chilled_compacting_clay')

    // 1000mB熔岩→1岩浆块
    ccb.chilled_compacting([
        'minecraft:magma_block'
    ], [
        Fluid.of('minecraft:lava', 1000)
    ]).id('tutorial:chilled_compacting_magma')
})
```
