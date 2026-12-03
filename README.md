# KsCoinExchange — 金币 ⇄ 点券 每日浮动汇率兑换插件

**金币⇄点券每日浮动汇率兑换插件，每日汇率在管理员设定的区间内随机浮动，跨天自动刷新，历史汇率箱子界面可翻页查询，支持多种交互方式**
**理论上支持 1.8.8 ~ 26.3 全版本服务端，自动识别版本并选择对应交互方式，欢迎大家反馈意见和BUG**

---

## 一、功能

- **每日浮动汇率**：1 点券 = N 金币，每天在配置的区间内随机生成一个新汇率（默认 800~1200），每天固定时间刷新。
- **双向兑换**：金币 → 点券无手续费；点券 → 金币扣 5% 手续费（可配置）。
- **可视化 GUI**：主菜单箱子界面 → 数字输入（铁砧或按钮，按版本自动选）→ 历史汇率箱子界面（材质随汇率高低变化，可翻页）。
- **历史汇率查询**：保留最近 N 天的汇率记录，箱子界面翻页查看。
- **每日限额**（可选）：限制每人每天兑换的点券/金币总量。
- **OP 汇率管理**：调整随机区间、手动设定当日汇率、立即重随机。

## 二、前置插件

**任何版本都必须装（缺一不可）**：

| 插件 | 作用 | 备注 |
|---|---|---|
| **Vault** | 金币系统的桥接层 | SpigotMC 下载 |
| **PlayerPoints** | 点券系统 | 1.12.2 及以下需装旧版 3.2.x（新版 3.3.x 要求 1.13+） |
| **任一经济插件** | 实际存储金币 | 推荐 EssentialsX；已有的 CMI、Craftconomy 等也行 |

**按服务端版本选装**：

| 服务端版本 | 额外插件 | 结果 |
|---|---|---|
| 1.20.4 ~ 最新版 | 无 | 原生铁砧输入 |
| 1.13 ~ 1.20.3 | **ProtocolLib 5.x**（可选） | 装了 = 铁砧输入；不装 = 箱子菜单（+/- 按钮调数量），功能完全一样 |
| 1.8.8 ~ 1.12.2 | 无 | 箱子菜单（ProtocolLib 5.x 不支持这些老版本） |

**注意**：ProtocolLib 5.4.0 在 1.20.4 上会报 `Unsupported class file major version 68` 并崩溃——这是 ProtocolLib 自带的 ByteBuddy 与新版 Java 的兼容问题，与 KsCoinExchange 无关。1.20.4+ 的服务器**不需要也不要装 ProtocolLib**，直接用原生铁砧即可；如果一定要用，请装 ProtocolLib 5.3.0 或更早版本。

## 三、数字输入方式（自动识别，无需配置）

| 服务端版本 | 输入方式 | 说明 |
|---|---|---|
| 1.20.4 ~ 最新版 | **原生铁砧** | 在铁砧重命名框输入数字，输出格实时显示报价，拿走 = 确认 |
| 1.13 ~ 1.20.3（装了 ProtocolLib 5.x） | **ProtocolLib 铁砧** | 发包伪造铁砧窗口，体验同上 |
| 1.13 ~ 1.20.3（没装 ProtocolLib） | **箱子菜单** | 点 +/- 按钮调数量，点确认 |
| 1.8.8 ~ 1.12.2 | **箱子菜单** | 同上 |

可在 `config.yml` 用 `anvil-mode` 强制指定：`AUTO`（默认）/ `NATIVE_ONLY` / `PROTOCOL_LIB` / `CHEST`。
ProtocolLib 铁砧若初始化失败，会自动降级为箱子菜单并在控制台打印日志，不影响兑换功能。

## 四、玩法

### 汇率规则
- 每天在 `[rate-min, rate-max]` 区间内随机一个整数作为当日汇率（默认 800~1200）。
- 每天 `daily-reset-time`（默认 04:00）刷新；玩家跨天登录或定时任务也会兜底刷新。
- 历史汇率保存在 `plugins/KsCoinExchange/rates.txt`。

### 两个方向

| 方向 | 消耗 | 获得 | 手续费 |
|---|---|---|---|
| 金币 → 点券 | `N × 汇率` 金币 | `N` 点券 | 无 |
| 点券 → 金币 | `N` 点券 | `round(N × 汇率 × 95%)` 金币 | 5%（可配置） |

> 玩家输入的数字统一是「想兑换的**点券数**」。

### 玩家指令

| 指令 | 说明 |
|---|---|
| `/exch` | 打开兑换主菜单（箱子界面） |
| `/exch rate` | 查看今日汇率和浮动区间 |
| `/exch history` | 打开历史汇率界面（箱子，可翻页） |
| `/exch c2p <点券数>` | 金币换点券，例如 `/exch c2p 10` |
| `/exch p2c <点券数>` | 点券换金币，例如 `/exch p2c 10` |
| `/exch help` | 显示帮助 |

别名：`/exchange`、`/dh`。`c2p` = coin to point，`p2c` = point to coin。

### OP 指令（权限 `kscoincx.admin`）

| 指令 | 说明 |
|---|---|
| `/exchadmin set <min> <max>` | 设置汇率随机区间，写入 config.yml，重启后保留 |
| `/exchadmin setrate <rate>` | 直接设定今日汇率（当天不会被随机覆盖） |
| `/exchadmin reroll` | 立即在区间内重新随机今日汇率 |
| `/exchadmin info` | 查看汇率、区间、手续费、限额、服务端版本、当前输入方式 |
| `/exchadmin reload` | 重载 config.yml |

别名：`/exa`。

**GUI 文字样式**：界面标题和物品名为加粗非斜体；lore 为非斜体不加粗。

## 五、权限

| 权限 | 默认 | 说明 |
|---|---|---|
| `kscoincx.use` | 所有人 | 使用兑换功能 |
| `kscoincx.admin` | OP | 管理汇率 |

## 六、配置文件 config.yml

```yaml
settings:
  rate-min: 800              # 汇率区间下限
  rate-max: 1200             # 汇率区间上限
  point-to-coin-fee: 0.05    # 点券→金币手续费（0.05 = 5%）
  daily-reset-time: "04:00"  # 每日刷新时间
  history-days: 28           # 历史汇率保留天数
  daily-limit-points: 0      # 每人每天最多兑换点券数（0 = 不限）
  daily-limit-coins: 0       # 每人每天最多兑换金币数（0 = 不限）
  anvil-mode: AUTO           # AUTO / NATIVE_ONLY / PROTOCOL_LIB / CHEST

messages:                    # 所有提示文本，支持 & 颜色代码
  prefix: "&8[&6兑换&8] &r"
  ...
```

`/exchadmin set` 会把新区间直接写回 config.yml，不需要手动改文件。

## 七、常见问题

**Q：铁砧界面打不开 / 没有重命名框？**
A：插件会自动在铁砧第一格放一张纸。如果客户端有 UI mod 干扰，或 ProtocolLib 铁砧初始化失败，改用指令 `/exch c2p <数量>`，或把 `anvil-mode` 改成 `CHEST`。

**Q：汇率几点刷新？**
A：默认服务器本地时间 04:00，改 config.yml 的 `daily-reset-time`。

**Q：手动设定的汇率会被每日随机覆盖吗？**
A：不会。`/exchadmin setrate` 设定的当日汇率当天有效；`/exchadmin reroll` 可以强制覆盖。

**Q：兑换失败钱会扣吗？**
A：不会。扣款成功但加款失败时会自动退款回滚。

**Q：怎么限制玩家每天兑换量？**
A：把 `daily-limit-points` 或 `daily-limit-coins` 设成非 0 值，主菜单会显示已用额度。

**Q：1.20.4+ 装了 ProtocolLib 后服务器报错？**
A：这是 ProtocolLib 5.4.0 与新版 Java 的兼容问题（`Unsupported class file major version 68`），与本插件无关。1.20.4+ 不需要 ProtocolLib，删掉即可；如其他插件依赖它，改装 ProtocolLib 5.3.0 或更早版本。
