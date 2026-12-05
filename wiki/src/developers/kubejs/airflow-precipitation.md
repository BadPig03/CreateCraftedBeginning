---
title: 气流析出
description: 气流析出KubeJS配方：气体原料、混合产物与加工时间。
editLink: false
---

# 气流析出 {#airflow-precipitation}

**语法：** `airflow_precipitation(outputs[], gasInput)`

::: info 用途
旋风人蓄风室处于劲风状态时，持续消耗下方气密工作盆内的气体并析出物品或流体。
:::

**功能：**

- 输入为1项气体原料。
- 输出可混合物品和流体，最多9项物品和2项流体。使用`[]`设置空产物。
- `.processingTime(ticks)`设置加工时间，单位为tick，必须为正整数。默认为40tick。
- 支持[气体标签](./gas-tags.md)和[概率物品产物](./item-outputs.md#chance)，不设压力条件。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 300GU高能自然空气→2黏土球(每个25%概率)+100mB水
    ccb.airflow_precipitation([
        CCBItem.of('minecraft:clay_ball', 2).withChance(0.25),
        Fluid.of('minecraft:water', 100)
    ], CCBGas.of('createcraftedbeginning:energized_natural_air', 300))
        .processingTime(30)
        .id('tutorial:airflow_natural')
})
```
