# 经脉 · 匾联碑刻

能写大字的匾、联、碑、旗、灯笼和木牌，用来换掉原版告示牌。模组 ID `meridian_plaques`，Minecraft 26.2，Fabric。

## 现有种类
| 物品 | 方块 | 尺寸 | 最多几个字 |
|---|---|---|---|
| 横匾：黑漆金字、朱漆金字、原木刻字 | `lintel_black`、`lintel_red`、`lintel_wood` | 宽 2～5 格 | 5，另可落款 8 字 |
| 斗匾（门楼、山门用）：石青地金字，两格高 | `gate_plaque` | 宽 3 或 5 格 | 5，另可落款 8 字 |
| 竖匾：同上三种 | `hanging_black`、`hanging_red`、`hanging_wood` | 高 2～3 格 | 4 |
| 木牌 | `board_standing`（插地）、`board_wall`（钉墙） | 1 格 | 8，超过 5 字分两行 |
| 楹联（一条）：同横匾三种 | `couplet_black`、`couplet_red`、`couplet_wood` | 高 2～4 格 | 9 |
| 石碑 | `stele` | 高 2～3 格 | 碑额 4，碑文 120 字、最多 10 列 |
| 界碑 | `milestone` | 1 格 | 6 |
| 酒旗：素布、青布、朱布 | `banner_white`、`banner_blue`、`banner_red` | 1 格，布垂到下一格 | 2，两面都写 |
| 灯笼：白纸、红纸 | `lantern_white`、`lantern_red` | 1 格，亮度 14，旧款 10 | 2，前后都写 |

## 怎么用
- 对着墙面右键挂上；横匾、竖匾挂在梁下也行。木牌点地面是插地，点墙面是钉墙。
- 横匾先按 3 格宽放，两边不够就放 2 格宽。3、5 格宽的以点的那格为中心；2、4 格宽的以那格和它右手边那格的缝为中心，挂双开门上不偏。放好后打开编辑界面，之后右键可以再改。
- 编辑界面可选文字、落款、字体、字色、排向、字号、尺寸和新旧。放不下的尺寸不列出来。
- 楹联一副是两条，各写各的，看联的人右手边是上联。
- 楹联可以贴墙、贴柱；酒旗只能贴墙，下面要空一格；灯笼点墙面是挑出来，点顶面是吊着；石碑、界碑要立在地上，会挡人。
- 碑文在编辑界面右上角写，换行就是另起一列；字号自动挑放得下的最大一档。
- 占几格的匾，拆任何一格都整块掉，只掉一块。掉下来的匾留着字，尺寸和新旧要重选。
- 背后的墙和上方的梁都没了，匾会掉。
- 建筑自带的匾（`fixed`）只有创造模式能改。

## 方块状态
- `facing`：字朝的方向。`old`：旧款。
- 横匾、斗匾 `width`；竖匾、楹联、石碑 `height`：尺寸。灯笼 `wall`：挑在墙上，否则吊着。
- `seam`：只管 2、4 格宽的横匾。`true` 以 `mid` 和右手边那格的缝为中心，新挂的都是；缺省 `false` 以 `mid` 为中心，是早先版本放下的，读档后留在原处。直接写方块状态（`/setblock`、结构文件）要自己写上 `seam=true`。
- `part`：4、5 格宽的横匾占三格，`mid`、`left`、`right`，左右按看匾的人算；3 格高的竖匾占两格，`mid` 和它上面的 `top`。斗匾不论宽窄都占六格：下排 `mid`、`left`、`right`，上排 `up1`、`top_left`、`top_right`；5 格宽的左右还各伸出一格，要留空。楹联、石碑几格高就占几格，从下往上是 `mid`、`up1`、`up2`、`up3`。字存在 `mid` 那格的方块实体里。

## 方块实体 `meridian_plaques:plaque`
```
{inscription:{text:"悦来客栈",signature:"癸卯年春",font:"meridian_plaques:kai",
              color:"gold",direction:"right_to_left",scale:100},fixed:1b}
```
- `color`：`gold` 金、`vermilion` 朱、`ink` 墨、`white` 白、`azurite` 石青。
- `direction`：`right_to_left`、`left_to_right`；竖匾不看这个。
- `scale`：40～100。
- `body`：碑文，只有石碑留，`\n` 分列。

## 字体
- 现有 `kai` 正楷、`xing` 行书、`cao` 草书、`hei` 黑体。`small` 文楷只写落款，界面不列。
- 加一种字体：资源包里放字体文件和 `assets/<命名空间>/plaque_fonts/<名>.json`，不用改代码：
  `{"file": "命名空间:plaque_fonts/x.ttf", "name": "翻译键", "order": 5}`；加 `"listed": false` 就不在界面里列。
- 三种书法字体各收了约 3950 个字（常用字加全队文案里用到的），黑体收了约 6800 个。缺字依次用黑体、文楷、原版点阵字，都没有就画空框，每种字体只在日志里提示一次。
- 字体的作者、出处和许可证见 `NOTICE`。

## 画字
每种写法只烘一次，字拼在几张共用的大图上，同一张大图上的字一次画完；写法相同的匾共用。远处改用缩小的贴图，20 秒没人看就收回。96 格外不画字。

酒旗的布由客户端画，跟着时间摆，每面错开；40 格外折得粗一些。

## 建筑模板怎么放
模板的 `anchors.json` 里写 `plaque`，一块一条：
```
{"kind":"lintel_black","size":3,"text":"清风茶馆","font":"kai","color":"gold","pos":[4,5,2],"facing":"north"}
```
- `kind`：上表的方块名。`size`：几格宽或几格高，不写用最小的。
- `pos`：占位告示牌那一格，原来的方块直接换掉。3、5 格宽的横匾以它为中心；2、4 格宽的以它和右手边（面对匾看）那格的缝为中心，双开门用这两种。斗匾以它为下排正中，楹联、竖匾、石碑从它往上。
- `facing`：字在模板里朝哪边，落的时候跟着模板转。
- 可不写：`font`（不带命名空间算本模组的）、`color`、`direction`、`signature`、`body`、`old`、`wall`（只管灯笼）。不写 `color` 用这种匾本来的字色。
- 楹联一副写两条，各有各的 `pos`。
- 街面上的招牌（店招、门匾）用深底的匾（`lintel_black`、`lintel_red`、`hanging_black`、`hanging_red`、`gate_plaque`），字色只用 `gold` 或 `white`。木底写朱字、石青字，24 格外就看不清，只放屋里或贴近看的地方。

代码里：
```java
PlaqueTemplate plaque = PlaqueTemplate.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
plaque.place(level, worldPos, rotation);   // worldPos 是 pos 按模板转好的世界坐标
```
要在模板的方块都落完之后调用。匾盖到的贴墙告示牌会一起拆掉，悬挂的吊牌不动。放不下时换小一号（横匾 5 换 3、4 换 2，中线不挪），最小的也放不下就返回 `false`，世界不动；放上的都是 `fixed`。`kind`、`size` 写错会抛 `IllegalArgumentException`。
