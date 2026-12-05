---
title: 物品产物
description: 使用CCBItem设置配方物品产物的数量和概率。
editLink: false
---

# 物品产物 {#item-outputs}

**语法：** `CCBItem.of(item)`或`CCBItem.of(item, count)`

**参数：**

- `item`：具体物品ID或用`Item.of(...)`创建的物品堆。
- `count`：产物数量。

## 产出概率 {#chance}

- 使用`.withChance(p)`可以按概率`p`对每个物品单独判定。
- 概率`p`的取值范围为$(0, 1]$，允许小数，默认为1。

## 示例 {#examples}

```js
// 固定产出1铁粒
const ironNugget = CCBItem.of('minecraft:iron_nugget')

// 两个黏土球分别有25%的概率产出；因此一次可能产出0、1或2个
const clayBalls = CCBItem.of('minecraft:clay_ball', 2).withChance(0.25)
```
