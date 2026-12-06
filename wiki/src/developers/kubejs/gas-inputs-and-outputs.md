---
title: 气体原料与产物
description: 使用CCBGas设置配方的气体种类、气体的量与压力条件。
editLink: false
---

# 气体原料与产物 {#gas-inputs-and-outputs}

**语法：** `CCBGas.of(gas, amount)`

- **原料：** 使用具体气体ID或[气体标签](./gas-tags.md)，可设置压力条件。
- **产物：** 只能使用具体气体ID，不能设置压力条件。

## 气体量与压力 {#pressure}

- `amount`：每份配方的气体量，单位为`GU`，必须为正整数。
- 压力值以`Pa`为单位，必须为非负整数。游戏内`1atm`等价于`100000Pa`。
- `.minimumPressure(Pa)`：每份扣气前所需的最低供气压力。
- `.maximumPressure(Pa)`：每份扣气前允许的最高供气压力。

刚好达到最低压力且气量足够时，可以加工一份。扣气后如果低于门槛，这一份仍算完成；批量加工时，下一份要重新满足压力条件。

## 示例 {#examples}

```js
// 100GU自然空气，可作原料或产物
const air = CCBGas.of('createcraftedbeginning:natural_air', 100)

// 100GU高能气体标签中的气体
const energizedAir = CCBGas.of('#createcraftedbeginning:energized', 100)

// 供气压力至少为1000000Pa时，可扣除100GU自然空气
const pressurizedAir = air.minimumPressure(1000000)

// 扣除每份100GU前，供气压力须在1000000Pa至2000000Pa之间（含两端）
const pressurizedEnergizedAir = energizedAir.minimumPressure(1000000).maximumPressure(2000000)
```
