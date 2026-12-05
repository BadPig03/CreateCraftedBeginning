---
title: 旋风人冷却室
description: 旋风人冷却室KubeJS冷源配方：用物品或流体补充冷却时间。
editLink: false
---

# 旋风人冷却室 {#breeze-cooler}

**语法：** `cooling(input, coolingTicks)`

::: info 用途
消耗物品或流体补充冷却时间，为设备提供冷源。
:::

**功能：**

- 输入为1项物品或流体原料。
- `coolingTicks`设置每份原料的冷却时间，单位为tick，必须为正整数。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1紫水晶碎片→补充300tick冷却时间
    ccb.cooling('minecraft:amethyst_shard', 300)
        .id('tutorial:cooling_item')

    // 100mB水→补充80tick冷却时间
    ccb.cooling(Fluid.of('minecraft:water', 100), 80)
        .id('tutorial:cooling_fluid')
})
```
