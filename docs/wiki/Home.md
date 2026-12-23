# 经脉 · 匾联碑刻

能写大字的匾和木牌，用来换掉原版告示牌。模组 ID `meridian_plaques`，Minecraft 26.2，Fabric。

## 现有种类
| 物品 | 方块 | 尺寸 | 最多几个字 |
|---|---|---|---|
| 横匾：黑漆金字、朱漆金字、原木刻字 | `lintel_black`、`lintel_red`、`lintel_wood` | 宽 2～5 格 | 5，另可落款 8 字 |
| 竖匾：同上三种 | `hanging_black`、`hanging_red`、`hanging_wood` | 高 2～3 格 | 4 |
| 木牌 | `board_standing`（插地）、`board_wall`（钉墙） | 1 格 | 8，超过 5 字分两行 |

楹联、石碑、界碑、酒旗、灯笼字还没做。

## 怎么用
- 对着墙面右键挂上；横匾、竖匾挂在梁下也行。木牌点地面是插地，点墙面是钉墙。
- 横匾先按 3 格宽放，两边不够就放 2 格宽。放好后打开编辑界面，之后右键可以再改。
- 编辑界面可选文字、落款、字体、字色、排向、字号、尺寸和新旧。放不下的尺寸不列出来。
- 占几格的匾，拆任何一格都整块掉，只掉一块。掉下来的匾留着字，尺寸和新旧要重选。
- 背后的墙和上方的梁都没了，匾会掉。
- 建筑自带的匾（`fixed`）只有创造模式能改。

## 方块状态
- `facing`：字朝的方向。`old`：旧款。
- 横匾 `width`、竖匾 `height`：尺寸。
- `part`：4、5 格宽的横匾占三格，`mid`、`left`、`right`，左右按看匾的人算；3 格高的竖匾占两格，`mid` 和它上面的 `top`。字存在 `mid` 那格的方块实体里。

## 方块实体 `meridian_plaques:plaque`
```
{inscription:{text:"悦来客栈",signature:"癸卯年春",font:"meridian_plaques:kai",
              color:"gold",direction:"right_to_left",scale:100},fixed:1b}
```
- `color`：`gold` 金、`vermilion` 朱、`ink` 墨、`white` 白、`azurite` 石青。
- `direction`：`right_to_left`、`left_to_right`；竖匾不看这个。
- `scale`：40～100。

## 字体
- 现有 `kai` 正楷、`xing` 行书、`cao` 草书、`hei` 黑体。`small` 文楷只写落款，界面不列。
- 加一种字体：资源包里放字体文件和 `assets/<命名空间>/plaque_fonts/<名>.json`，不用改代码：
  `{"file": "命名空间:plaque_fonts/x.ttf", "name": "翻译键", "order": 5}`；加 `"listed": false` 就不在界面里列。
- 自带的字体只收了约 3780 个常用字。缺字依次用黑体、文楷、原版点阵字，都没有就画空框，每种字体只在日志里提示一次。
- 字体的作者、出处和许可证见 `NOTICE`。

## 画字
每种写法烘成一张贴图，之后每帧只贴图；写法相同的匾共用。远处改用缩小的贴图，20 秒没人看就收回。96 格外不画字。
