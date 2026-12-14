---
title: 面向开发者
description: Create Crafted Beginning的KubeJS接口与整合包定制文档。
---

# 面向开发者 {#for-developers}

通过KubeJS定制配方、气体和设备行为。

## KubeJS {#kubejs}

- [气体注册](./kubejs/gas-registration.md)——创建自定义气体，设置外观和装备供气资格。
- [气体标签](./kubejs/gas-tags.md)——将多种气体加入同一标签，让配方接受其中任意一种。

### 配方基础 {#recipe-basics}

- [气体原料与产物](./kubejs/gas-inputs-and-outputs.md)——使用`CCBGas`设置输入和输出的气体种类与气量，以及原料的压力条件。
- [物品产物](./kubejs/item-outputs.md)——使用`CCBItem`设置物品产物的数量与概率。

### 机器配方 {#machine-recipes}

在`kubejs/server_scripts/`中使用`ServerEvents.recipes(...)`设置机器配方。修改脚本后可用`/reload`重新加载配方。

- [气体交换室](./kubejs/gas-exchange-chamber.md)——设置物品或流体的注气与抽气配方。
- [气密锻造机](./kubejs/forging-press.md)——使用必需的基底与可选附加原料，搭配独立设置的压头。
- [气密反应釜](./kubejs/reactor-kettle.md)——混合物品、流体和气体，设置加工时间与温度条件。
- [气密分离塔](./kubejs/fractionation-tower.md)——混合原料，按层输出分馏或冷凝产物。
- [旋风人蓄风室投喂](./kubejs/breeze-chamber.md)——设置投喂后的蓄风时间、状态和返还物品。
- [旋风人蓄风室气体转换](./kubejs/breeze-chamber-gas-conversion.md)——设置劲风时的蓄能配方与萎靡时的消散配方。
- [旋风人冷却室](./kubejs/breeze-cooler.md)——使用物品或流体补充冷却时间。
- [气流析出](./kubejs/airflow-precipitation.md)——在气密工作盆中用劲风使气体按批析出产物。
- [低温搅拌](./kubejs/chilled-mixing.md)——在工作盆中低温搅拌物品和流体。
- [低温压制](./kubejs/chilled-compacting.md)——在工作盆中低温压制物品和流体。
- [批量冰镇](./kubejs/chilling.md)——用冰镇气流加工物品。

### 设备处理器 {#device-handlers}

除方块注气和紫晶捕捉笼外，以下设备行为均在`kubejs/startup_scripts/`中注册，修改后需重启游戏或服务端。

- [压力档位](./kubejs/pressure-profiles.md)——气体释放和加农炮气球共用的选档与回退规则。
- [方块注气](./kubejs/block-gas-injection.md)——在`kubejs/server_scripts/`中设置气体交换室对方块的注气效果，执行`/reload`生效。
- [气密引擎](./kubejs/airtight-engine.md)——为气体设置做功系数和燃料等级上限。
- [特斯拉涡轮机](./kubejs/tesla-turbine.md)——设置气体随喷嘴气室压力变化的等级上限。
- [温控器](./kubejs/thermoregulator.md)——设置方块提供的加热或冷却值。
- [气密伸缩臂](./kubejs/airtight-extend-arm.md)——按气体设置耗气倍率、交互范围和击退加成。
- [气密盔甲](./kubejs/airtight-armor.md)——按气体设置各部位耗气倍率、鞘翅助推和效果防护。
- [气密手持钻](./kubejs/airtight-handheld-drill.md)——按气体设置伤害加成、耗气倍率、命中效果和附加提示。
- [升级材料](./kubejs/upgrade-materials.md)——查看或更换气密盔甲和气密手持钻的升级材料。
- [气密加农炮](./kubejs/airtight-cannon.md)——按气体设置风弹的伤害、耗气、外观和效果。
- [加农炮气球效果](./kubejs/cannon-balloon-effects.md)——按气球所在位置的环境压力设置尾迹和破裂效果。
- [天气弹](./kubejs/weather-flares.md)——按维度选择弹种、限制使用位置或接入自定义天气。
- [气体释放效果](./kubejs/gas-release.md)——按气体和压力档位设置排气效果，含[气密稳压泵排气](./kubejs/gas-release.md#regulator-pump-exhaust)。
- [大气抽气与环境压力](./kubejs/atmosphere-provider.md)——按位置设置开放管口的取气种类和环境压力。
- [紫晶捕捉笼](./kubejs/amethyst-capture-cage.md)——在`kubejs/server_scripts/`中调整捕捉名单或设置个体条件，执行`/reload`生效。
