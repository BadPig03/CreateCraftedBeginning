---
title: 升级材料
description: 用KubeJS更换气密盔甲和气密手持钻的升级材料，查看升级ID和默认材料。
editLink: false
pageClass: upgrade-materials
---

# 升级材料 {#upgrade-materials}

**语法：** `CCBEvents.airtightUpgradeMaterials(...)`中调用`event.set(upgradeId, itemId)`

::: info 用途
更换气密盔甲和气密手持钻安装升级所需的物品。
:::

**功能：**

- 安装升级时消耗1个材料，创造模式无需材料即可安装。
- 更换材料不影响已安装的升级。

## 参数 {#material-settings}

- `set`必须填写升级ID和材料ID。
- 安装升级时只匹配物品类型。
- 同一升级设置多次时，以最后一次有效设置为准。
- 未设置的升级使用[默认材料](#default-materials)。

| 参数          | 取值                                |
|-------------|-----------------------------------|
| `upgradeId` | [升级表](#default-materials)中的完整升级ID |
| `itemId`    | 单个已注册物品的完整ID，不能使用`minecraft:air`  |

## 升级与默认材料 {#default-materials}

四件盔甲的抗性升级默认各消耗1个终末合金。要单独更换某个部位的材料，请使用该部位的升级ID。

### 气密头盔 {#airtight-helmet}

| 升级       | 升级ID与默认材料                                                                                         |
|----------|---------------------------------------------------------------------------------------------------|
| 负面效果防护升级 | `createcraftedbeginning:negative_effect_protection`<br>材料：`createcraftedbeginning:milk_ice_cream` |
| 水下呼吸升级   | `createcraftedbeginning:water_breathing`<br>材料：`minecraft:nautilus_shell`                         |
| 护目镜升级    | `createcraftedbeginning:goggles`<br>材料：`create:goggles`                                           |
| 视野强化升级   | `createcraftedbeginning:vision_enhancement`<br>材料：`createcraftedbeginning:amethyst_collector_panel` |
| 自动进食升级   | `createcraftedbeginning:auto_feeding`<br>材料：`createcraftedbeginning:chocolate_ice_cream`          |
| 抗性升级     | `createcraftedbeginning:helmet_resistance`<br>材料：`createcraftedbeginning:end_alloy`               |

### 气密胸甲 {#airtight-chestplate}

| 升级     | 升级ID与默认材料                                                                                 |
|--------|-------------------------------------------------------------------------------------------|
| 鞘翅升级   | `createcraftedbeginning:elytra`<br>材料：`minecraft:elytra`                                  |
| 创造飞行升级 | `createcraftedbeginning:creative_flight`<br>材料：`createcraftedbeginning:breeze_core`       |
| 隐身升级   | `createcraftedbeginning:invisibility`<br>材料：`create:cardboard_chestplate`                 |
| 生命恢复升级 | `createcraftedbeginning:regeneration`<br>材料：`createcraftedbeginning:golden_ice_cream`     |
| 急迫升级   | `createcraftedbeginning:haste`<br>材料：`create:mechanical_drill`                            |
| 抗性升级   | `createcraftedbeginning:chestplate_resistance`<br>材料：`createcraftedbeginning:end_alloy`   |

### 气密护腿 {#airtight-leggings}

| 升级      | 升级ID与默认材料                                                                                     |
|---------|-----------------------------------------------------------------------------------------------|
| 弹射物反弹升级 | `createcraftedbeginning:projectile_deflection`<br>材料：`minecraft:shield`                       |
| 快速游泳升级  | `createcraftedbeginning:quick_swimming`<br>材料：`create:propeller`                              |
| 迅捷潜行升级  | `createcraftedbeginning:swift_sneak`<br>材料：`createcraftedbeginning:amethyst_sound_suppressor` |
| 挤压防护升级  | `createcraftedbeginning:entity_cramming_protection`<br>材料：`create:sturdy_sheet`               |
| 爆炸防护升级  | `createcraftedbeginning:blast_protection`<br>材料：`minecraft:crying_obsidian`                   |
| 抗性升级    | `createcraftedbeginning:leggings_resistance`<br>材料：`createcraftedbeginning:end_alloy`         |

### 气密靴子 {#airtight-boots}

| 升级     | 升级ID与默认材料                                                                                      |
|--------|------------------------------------------------------------------------------------------------|
| 环境防护升级 | `createcraftedbeginning:environmental_protection`<br>材料：`createcraftedbeginning:aerogel_block` |
| 摔落防护升级 | `createcraftedbeginning:fall_damage_protection`<br>材料：`minecraft:slime_block`                  |
| 跳跃强化升级 | `createcraftedbeginning:jump_enhancement`<br>材料：`create:weighted_ejector`                      |
| 移动效率升级 | `createcraftedbeginning:movement_efficiency`<br>材料：`create:belt_connector`                     |
| 践踏升级   | `createcraftedbeginning:stomp`<br>材料：`create:mechanical_press`                                 |
| 抗性升级   | `createcraftedbeginning:boots_resistance`<br>材料：`createcraftedbeginning:end_alloy`             |

### 气密手持钻 {#airtight-handheld-drill}

| 升级      | 升级ID与默认材料                                                                                        |
|---------|--------------------------------------------------------------------------------------------------|
| 采集优化升级  | `createcraftedbeginning:harvest_optimization`<br>材料：`create:precision_mechanism`                 |
| 磁铁升级    | `createcraftedbeginning:magnet`<br>材料：`create:brass_funnel`                                      |
| 经验转换升级  | `createcraftedbeginning:experience_conversion`<br>材料：`createcraftedbeginning:experience_cluster` |
| 液体替换升级  | `createcraftedbeginning:liquid_replacement`<br>材料：`create:mechanical_pump`                       |
| 气凝胶防护升级 | `createcraftedbeginning:aerogel_protection`<br>材料：`createcraftedbeginning:aerogel_block`         |
| 矿透升级    | `createcraftedbeginning:ore_vision`<br>材料：`createcraftedbeginning:amethyst_convex_lens`          |

过滤模式、容器破坏、轮廓显示和攻击模式是手持钻的自带功能，无需安装材料。

## 示例 {#examples}

将以下脚本放入`kubejs/startup_scripts/`，然后重启游戏或服务器。仅执行`/reload`不会更新升级材料。

```js
CCBEvents.airtightUpgradeMaterials(event => {
    // 将气密手持钻磁铁升级的安装材料从黄铜漏斗换成铁块。
    event.set('createcraftedbeginning:magnet', 'minecraft:iron_block')
})
```
