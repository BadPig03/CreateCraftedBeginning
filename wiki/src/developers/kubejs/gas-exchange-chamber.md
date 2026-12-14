---
title: 气体交换室
description: 气体交换室KubeJS配方：物品和流体的注气与抽气。
editLink: false
---

# 气体交换室 {#gas-exchange-chamber}

**语法：** `gas_injection(output, inputs[])`、`gas_extraction(outputs[], input)`

::: info 用途
气体交换室使用传送带或置物台加工物品；涉及流体的配方需要使用工作盆。
:::

**功能：**

- 注气时消耗气体交换室内的气体。气体原料支持[气体标签和压力条件](./gas-inputs-and-outputs.md)。
- 抽气时将气体产物存入气体交换室。气体产物只能使用具体气体ID。
- 支持[概率物品产物](./item-outputs.md#chance)。

## 工作模式与配方 {#exchange-mode}

| 工作模式 | 注气                   | 抽气                    |
|------|----------------------|-----------------------|
| 配方   | `gas_injection(...)` | `gas_extraction(...)` |
| 输入   | 1项物品或流体、1项气体         | 1项物品或流体               |
| 输出   | 1项物品或流体              | 1项物品或流体、1项气体          |

要直接给已放置的方块注气，见[方块注气](./block-gas-injection.md)。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1泥土+2000GU潮湿空气→1泥巴
    ccb.gas_injection('minecraft:mud', [
        'minecraft:dirt',
        CCBGas.of('createcraftedbeginning:moist_air', 2000)
    ]).id('tutorial:injection_mud')

    // 200mB水+75GU炽热空气→100mB熔岩
    ccb.gas_injection(Fluid.of('minecraft:lava', 100), [
        Fluid.of('minecraft:water', 200),
        CCBGas.of('createcraftedbeginning:ultrawarm_air', 75)
    ]).id('tutorial:injection_fluid')

    // 1任意树苗+50GU潮湿空气→1金合欢树叶(50%概率)
    ccb.gas_injection(
        CCBItem.of('minecraft:acacia_leaves').withChance(0.5),
        [
            Ingredient.of('#minecraft:saplings'),
            CCBGas.of('createcraftedbeginning:moist_air', 50)
        ]
    ).id('tutorial:injection_chance')

    // 1苔藓块→1泥土+1000GU潮湿空气
    ccb.gas_extraction([
        'minecraft:dirt',
        CCBGas.of('createcraftedbeginning:moist_air', 1000)
    ], 'minecraft:moss_block')
        .id('tutorial:extraction_moss')

    // 1红色蘑菇方块→1红色蘑菇+500GU孢子空气
    // 每份抽气前，气体交换室内的压力不得高于50000Pa
    ccb.gas_extraction([
        'minecraft:red_mushroom',
        CCBGas.of('createcraftedbeginning:spore_air', 500)
    ], 'minecraft:red_mushroom_block')
        .maximumPressure(50000)
        .id('tutorial:extraction_mushroom')
})
```
