# KsCoinExchange — 金币 ⇄ 点券 每日浮动汇率兑换插件（全版本）

**版本** 1.0.0 · **服务端** **1.8.8 ~ 最新版（含 26.x）** 自动识别 · **Java 字节码** Java 8 · **前置** Vault（+任意经济插件）、PlayerPoints

---

## 一、这个版本和 KsCoinExchangeX 的区别

| | KsCoinExchangeX | **KsCoinExchange（本版本）** |
|---|---|---|
| 支持版本 | 1.20.4+ | **1.8.8 ~ 最新版** |
| 字节码 | Java 21 | **Java 8**（老服务端也能跑） |
| 数字输入 | 铁砧 | **按版本自动选**：1.20.4+ 铁砧 / 1.13~1.20.3 ProtocolLib 铁砧 / 1.8.8~1.12.2 箱子菜单 |
| ProtocolLib | 不需要 | 可选（1.13~1.20.3 想用铁砧时装） |

## 二、安装

1. 把 `KsCoinExchange-1.0.0.jar` 丢进 `plugins/`。
2. 确认已安装：**Vault** + 一个经济插件（EssentialsX 等）、**PlayerPoints**。
3. （可选）**ProtocolLib 5.x**：只对 1.13 ~ 1.20.3 有用，装了就能用铁砧输入；不装就用箱子菜单，功能完全一样。
4. 重启，控制台会打印一行 `输入方式: xxx (模式 AUTO, 服务端 1.xx.x)`，告诉你当前用的是哪种输入方式。

## 三、数字输入方式（自动识别）

| 服务端版本 | 输入方式 | 说明 |
|---|---|---|
| 1.20.4 ~ 最新版 | **原生铁砧** | 在铁砧重命名框输入数字，输出格实时显示报价，拿走 = 确认 |
| 1.13 ~ 1.20.3（装了 ProtocolLib 5.x） | **ProtocolLib 铁砧** | 发包伪造铁砧窗口，体验同上 |
| 1.13 ~ 1.20.3（没装 ProtocolLib） | **箱子菜单** | 点 +/- 按钮调数量，点确认 |
| 1.8.8 ~ 1.12.2 | **箱子菜单** | 同上 |

可以在 `config.yml` 里用 `anvil-mode` 强制指定：`AUTO`（默认）/ `NATIVE_ONLY` / `PROTOCOL_LIB` / `CHEST`。

> **诚实说明**：ProtocolLib 铁砧这部分是通过反射调用 ProtocolLib，我没法在开发环境里真实发包测试。
> 如果在你服务器上打开铁砧报错，插件会自动降级为箱子菜单并在控制台打印日志，不影响兑换功能。
> 想稳定就用 `anvil-mode: CHEST` 或 `NATIVE_ONLY`。

## 四、玩法

### 汇率
- 1 点券 = N 金币，每天在 `[rate-min, rate-max]` 内随机（默认 800~1200）。
- 每天 `daily-reset-time`（默认 04:00）刷新，历史保存在 `plugins/KsCoinExchange/rates.txt`。

### 两个方向
| 方向 | 消耗 | 获得 | 手续费 |
|---|---|---|---|
| 金币 → 点券 | `N × 汇率` 金币 | `N` 点券 | 无 |
| 点券 → 金币 | `N` 点券 | `round(N × 汇率 × 95%)` 金币 | 5% |

### 指令
| 指令 | 说明 |
|---|---|
| `/exch` | 打开主菜单 |
| `/exch rate` | 查看今日汇率 |
| `/exch history` | 历史汇率（箱子，可翻页） |
| `/exch c2p <点券数>` | 金币换点券 |
| `/exch p2c <点券数>` | 点券换金币 |
| `/exchadmin set <min> <max>` | 设置汇率区间（写入 config） |
| `/exchadmin setrate <rate>` | 手动设定今日汇率 |
| `/exchadmin reroll` | 立即重随机 |
| `/exchadmin info` | 查看状态（含当前输入方式） |
| `/exchadmin reload` | 重载配置 |

**GUI 文字**：标题和物品名加粗非斜体；lore 不加粗不斜体。

## 五、权限
| 权限 | 默认 | 说明 |
|---|---|---|
| `kscoincx.use` | 所有人 | 使用兑换 |
| `kscoincx.admin` | OP | 管理汇率 |

## 六、配置
```yaml
settings:
  rate-min: 800
  rate-max: 1200
  point-to-coin-fee: 0.05
  daily-reset-time: "04:00"
  history-days: 28
  daily-limit-points: 0     # 0 = 不限
  daily-limit-coins: 0      # 0 = 不限
  anvil-mode: AUTO          # AUTO / NATIVE_ONLY / PROTOCOL_LIB / CHEST
```

## 七、源码编译

```
KsCoinExchange/
├── pom.xml
└── src/main/java/com/kaisa/kscoinexchange/   # 23 个类
    ├── KsCoinExchangePlugin.java   主类
    ├── ServerVersion.java          版本识别（含 26.x 格式）
    ├── GuiListener.java            GUI 事件 + 选输入方式
    ├── AnvilProvider.java          输入接口
    ├── NativeAnvilProvider.java    1.20.4+ 原生铁砧（反射）
    ├── ProtocolLibAnvilProvider.java  1.13~1.20.3 发包铁砧（反射 ProtocolLib）
    ├── ChestInputMenu.java         箱子菜单（低版本兜底）
    ├── RateManager / ExchangeMath / DailyLimitTracker   纯逻辑，28 个单测
    └── ...
```

