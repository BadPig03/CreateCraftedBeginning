---
title: 旋风人蓄风室气体转换
description: 旋风人蓄风室KubeJS气体转换配方：劲风时蓄能，萎靡时消散。
editLink: false
---

# 旋风人蓄风室气体转换 {#breeze-chamber-gas-conversion}

**语法：** `energization(gasOutput, gasInput)`、`dissipation(gasOutput, gasInput)`

::: info 用途
旋风人蓄风室从下方气密储罐取气，按当前状态转换气体。
:::

**功能：**

- 输入为1项气体原料。
- 输出为1项气体产物，使用具体气体ID。
- 使用`CCBGas.of(...)`设置气体种类和每批气量，单位为GU。
- 输入支持[气体标签和压力条件](./gas-inputs-and-outputs.md)。

## 状态与配方 {#gas-conversion}

| 蓄风室状态 | 使用的配方                 |
|-------|-----------------------|
| 劲风    | 蓄能`energization(...)` |
| 萎靡    | 消散`dissipation(...)`  |
| 无风    | 不转换气体                 |

## 示例 {#recipe}

假设已注册`tutorial:violet_air`（紫辉空气）和`tutorial:energized_violet_air`（高能紫辉空气）。

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning
    const violetAir = 'tutorial:violet_air'
    const energizedVioletAir = 'tutorial:energized_violet_air'

    // 100GU紫辉空气→90GU高能紫辉空气
    // 每份扣气前，下方气密储罐的压力不得低于1000000Pa
    ccb.energization(
        CCBGas.of(energizedVioletAir, 90),
        CCBGas.of(violetAir, 100).minimumPressure(1000000)
    ).id('tutorial:energization')

    // 100GU高能紫辉空气→80GU紫辉空气
    ccb.dissipation(
        CCBGas.of(violetAir, 80),
        CCBGas.of(energizedVioletAir, 100)
    ).id('tutorial:dissipation')
})
```
