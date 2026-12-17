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

- 输入为1项物品或流体原料。
- 可以设置1种[投喂效果](#feeding-effect)。物品配方也可以只指定返还物品。
- 支持[返还物品与优先级](#recipe-options)设置。
- 没有匹配的效果配方时，物品使用[默认蓄风时间算法](#default-wind)，流体按[流体投喂规则](#fluid-feeding)处理。

## 投喂效果 {#feeding-effect}

- 使用`.addWind(...)`或`.subtractWind(...)`设置蓄风时间变化量，单位为tick。增加量必须为$[1, 2147483647]$内的整数；扣减量必须为$[1, 2147483648]$内的整数。

| 方法                     | 效果                       |
|------------------------|--------------------------|
| `.addWind(ticks)`      | 增加剩余蓄风时间                 |
| `.subtractWind(ticks)` | 扣减剩余蓄风时间                 |
| `.clearIll()`          | 清除非创造状态下的萎靡，恢复无风状态       |
| `.cycleCreative()`     | 仅限物品，在无风、创造劲风和创造萎靡之间依次循环 |

## 流体投喂 {#fluid-feeding}

::: details 默认投喂效果的判定规则

没有匹配的流体配方时，按灌装或分液配方中对应食物的投喂效果计算。例如，泵入250mB蜂蜜与投喂1瓶蜂蜜的效果相同。巧克力按每250mB对应1块巧克力计算。

- 带有`#createcraftedbeginning:wind_charging_fluid_excluded`流体标签的原料不参与自动计算。
- 空容器不能是食物或可投喂物品，且须满足以下任一条件：
  - 带有`#createcraftedbeginning:wind_charging_containers`物品标签，默认包括玻璃瓶、碗和桶。
  - 与投喂该食物时返还的物品相同。
  - 将灌装后的食物分液，可取回原容器和等量的原流体。

同一流体对应多种食物时，按以下规则选择：

- 按1mB流体折算。都增加蓄风时间时，取增加最少的一项；都扣减时，取扣减最少的一项。增减量相同时，取每批用量较小的一项。
- 都清除萎靡时，取每批用量最大的一项。
- 投喂效果相互冲突时，不自动计算。可用`wind_charging(...)`直接指定流体的投喂效果。

:::

## 返还物品与优先级 {#recipe-options}

- 使用`.returnItem(...)`指定返还物品，返还概率必须为1。仅限物品配方。单独使用时，不改变投喂条件和投喂效果。
- 使用`.priority(...)`设置优先级，传入值必须为$[-2147483648, 2147483647]$内的整数。省略此调用时默认为0。
- 设置投喂效果的配方和只指定返还物品的配方分别匹配。每类取优先级最高的一条；优先级相同时，按配方ID排序取第一条。
- 返还顺序：投喂效果配方指定的物品→单独指定的返还物品→食用后容器→合成剩余物品。只返还首个匹配项，均不匹配时不返还。

## 默认蓄风时间算法 {#default-wind}

- 没有匹配的效果配方时，带有`#createcraftedbeginning:wind_charging_excluded`标签的物品无法投喂。
- 默认算法要求物品有食物属性，且食物值$F$大于0。
- 增减的时长$T$以tick为单位，向上取整，最多为2147483647tick：

$$
T = \min\left(2^{31}-1,\,\left\lceil 100\,F^{1.39858}\,|M| \right\rceil\right)
$$

蓄风倍率$M$为正时增加$T$，为负时扣减$T$。

::: details 具体计算过程

1. 食物值：$N$为营养值，$S$为饱和度。

   $$
   F = \frac{N}{2} + S
   $$

2. 效果分：把每项食物效果的得分相加。

   $$
   E = \sum_i s_i\,(a_i + 1)\,p_i\,d_i
   $$

   - $s_i$为效果方向，正面取1、负面取-1、中性取0。
   - $a_i$为效果的等级数减1。触发概率$p_i$限制在0~1之间。
   - 瞬间效果的时长系数$d_i$为1，无限时长为2；限时效果按持续的tick数$t_i$计算：

     $$
     d_i = \min\left(2,\,\frac{\ln\!\bigl(1+\max(1,\frac{t_i}{20})\bigr)}{\ln 31}\right)
     $$

   - 如果$|E| < 10^{-9}$，则按0计算。

3. 蓄风倍率：根据效果分$E$计算。

   $$
   M = \begin{cases}
     E + 1, & E \ge 0, \\
     2\,\min(1,-E)\,(E-1), & E < 0.
   \end{cases}
   $$

面包的营养值和饱和度分别为5和6，没有其他效果，所以$F=8.5$、$M=1$。代入上式：

$$
T = \left\lceil 100 \times 8.5^{1.39858} \right\rceil = 1995
$$

:::

## 示例 {#recipe}

```js
ServerEvents.recipes(event => {
    const ccb = event.recipes.createcraftedbeginning

    // 1建筑工茶饮→按默认算法计算蓄风时间，返还1玻璃瓶
    ccb.wind_charging('create:builders_tea')
        .returnItem('minecraft:glass_bottle')
        .priority(10)
        .id('tutorial:wind_builders_tea')

    // 250mB蜂蜜→增加800tick蓄风时间（默认为745tick）
    ccb.wind_charging(Fluid.of('create:honey', 250))
        .addWind(800)
        .id('tutorial:wind_honey')

    // 1腐肉→扣减100tick蓄风时间
    ccb.wind_charging('minecraft:rotten_flesh')
        .subtractWind(100)
        .id('tutorial:wind_rotten_flesh')

    // 1牛奶桶→清除萎靡，按默认规则返还空桶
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
