---
title: 旋风人蓄风室投喂
description: 旋风人蓄风室KubeJS投喂配方：设置蓄风时间、状态和返还物品。
editLink: false
---

# 旋风人蓄风室投喂 {#breeze-chamber}

**语法：** `wind_charging(input)`

::: info 用途
使用物品或流体改变旋风人蓄风室的蓄风时间和状态。
:::

**功能：**

- 输入为1项物品或[流体原料](#fluid-feeding)。
- 每条配方设置1种[投喂效果](#feeding-effect)。物品配方也可以只设置[返还物品](#recipe-options)。

## 投喂效果 {#feeding-effect}

`ticks`为正整数，单位为tick。

| 方法                     | 效果                       |
|------------------------|--------------------------|
| `.addWind(ticks)`      | 增加蓄风时间，最多2147483647tick   |
| `.subtractWind(ticks)` | 扣减蓄风时间，最多2147483648tick   |
| `.clearIll()`          | 清除非创造状态下的萎靡，恢复无风状态       |
| `.cycleCreative()`     | 仅限物品，在无风、创造劲风和创造萎靡之间循环   |

## 流体投喂 {#fluid-feeding}

- 使用`Fluid.of(fluidId, amount)`作为`input`，`amount`为每份用量，单位为mB。
- 投喂效果可选`.addWind(ticks)`、`.subtractWind(ticks)`或`.clearIll()`。

## 返还物品与优先级 {#recipe-options}

- 使用`.returnItem(item)`指定返还物品，仅限物品配方，返还概率必须为1。单独使用时不改变投喂效果。
- 使用`.priority(value)`设置优先级，取值为$[-2147483648, 2147483647]$内的整数，默认为0。数值越大，优先级越高。

## 投喂标签 {#default-wind}

- 物品标签`createcraftedbeginning:wind_charging_excluded`：禁用物品的默认投喂效果。
- 物品标签`createcraftedbeginning:wind_charging_containers`：添加空容器。
- 流体标签`createcraftedbeginning:wind_charging_fluid_excluded`：禁用流体自动获得的投喂效果。

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1建筑工茶饮→返还1玻璃瓶，不改变投喂效果
    ccb.wind_charging('create:builders_tea')
        .returnItem('minecraft:glass_bottle')
        .priority(10)
        .id('tutorial:wind_builders_tea')

    // 250mB蜂蜜→增加800tick蓄风时间
    ccb.wind_charging(Fluid.of('create:honey', 250))
        .addWind(800)
        .id('tutorial:wind_honey')

    // 1腐肉→扣减100tick蓄风时间
    ccb.wind_charging('minecraft:rotten_flesh')
        .subtractWind(100)
        .id('tutorial:wind_rotten_flesh')

    // 1牛奶桶→清除萎靡
    ccb.wind_charging('minecraft:milk_bucket')
        .clearIll()
        .id('tutorial:wind_clear_ill')

    // 1创造冰淇淋→在无风、创造劲风和创造萎靡之间循环
    ccb.wind_charging('createcraftedbeginning:creative_ice_cream')
        .cycleCreative()
        .id('tutorial:wind_cycle_creative')
})

ServerEvents.tags('item', event => {
    // 将兔肉煲加入禁喂标签
    event.add('createcraftedbeginning:wind_charging_excluded', 'minecraft:rabbit_stew')
})
```
