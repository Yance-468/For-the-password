# Not a assword

> 一个给 Minecraft 服务器用的「连接密码 + 防爆破 + 机器码封禁」模组。
>
> 支持 **NeoForge 1.21.1** 与 **Forge 1.20.1** 两个版本。
> 服务端显示名 **For the password**，客户端显示名 **Not a assword**（同一个 modId `serverpassword`）。

## 功能

- **连接前弹出密码框**：点「加入服务器」时先输入密码，输对方可连接。
- **密码只能是数字 0-9**。
- **多密码库 + 传输加密**：加密库通过代换表把数字映射成字符/拼音/字母，网络上传输的是密文。
- **E2EE 端到端加密**：客户端和服务器各持同一把预共享密钥（`config/serverpassword.key`），下发的密码库和上报的密码都用 AES-256-GCM 加密传输。
- **密码库不落客户端磁盘**：库由服务器连接时下发到客户端内存，密码发出后立即清空。
- **每次连接随机选库**：服务器在每次连接随机选一个库，客户端用同一个库加密。
- **防爆破封禁**：同一 IP 连续错误 10 次封禁 10 分钟，25 次封禁 10 小时。
- **机器码封禁（按硬件组件）**：管理员可一条指令封禁玩家机器码里拿到的多个硬件组件（CPU / 主板 / BIOS / UUID / 硬盘 / 内存 / 显卡 / MachineGuid / 网卡 MAC 的单独 SHA-256）；换掉一个硬件，其他组件仍能识别并封禁，换号、换 IP 都进不来。
- **没装模组会踢出**：5 秒内没收到密码的客户端会被踢。

## 版本

| 版本 | 加载器 | MC 版本 | 构建方式 |
|---|---|---|---|
| `serverpassword-1.21.1-neoforge.jar` | NeoForge | 1.21.1 | 手动 javac（见 `build.ps1`）|
| `serverpassword-1.20.1-forge.jar` | Forge | 1.20.1 | ForgeGradle 6（见 `serverpassword-1201/`）|

## 安装

1. 服务端放 `For the password-<版本>-<加载器>.jar` 到 `mods/`（如 `For the password-1.21.1-neoforge.jar`）
2. 客户端放 `Not a assword-<版本>-<加载器>.jar` 到 `mods/`
3. 首次启动后生成配置文件；服务器还会生成 `config/serverpassword.key`（见下文 E2EE）

## 配置

### 服务器 `config/serverpassword.txt`

```ini
enabled=true
# 0=随机（每次连接随机选一个） 1~4=强制指定
library=0
# 服务器访问密码（只能数字 0-9，留空=不校验）
password=114514
# 连续错误达到多少次封禁 10 分钟
ban10MinuteThreshold=10
# 连续错误达到多少次封禁 10 小时
ban10HourThreshold=25
```

### 服务器 `config/serverpassword-libraries.txt`

密码库**不写死在模组里**，由这个外部文件提供。每库 10 个，空格分隔，顺序对应数字 0..9：

```ini
library1=) ! @ # $ % ^ & * (
library2=ling yi er san si wu liu qi ba jiu
library3=q w e r t y u i o p
library4=5 0 9 8 7 6 1 2 3 4
```

### 服务器 `config/machinebans.txt`

机器码封禁列表（由 `/serverpassword ban` 自动写入）：

```
# 机器码 SHA-256 玩家名
a1b2c3... KuangHou
```

### 客户端

客户端**不需要**库文件；只需要在 `config/serverpassword.txt` 填同一个数字密码（或者进游戏后 `/serverpassword 密码` 设置）。

### E2EE 端到端加密（双端都必填）

客户端和服务器各持同一把预共享密钥 `config/serverpassword.key`（64 位十六进制 = 32 字节 AES-256 密钥）：

1. 服务器（专用服务器）首次启动会自动生成 `config/serverpassword.key`，并在日志里提示
2. 把服务器的 `config/serverpassword.key` **复制到每个客户端的 `config/serverpassword.key`**（内容必须一致）
3. 客户端不会自动生成密钥；没放密钥时聊天栏会提示，无法登录

服务器下发的密码库、客户端上报的密码都会先用 **AES-256-GCM**（随机 nonce，带认证标签）加密，密钥本身不通过游戏网络传输。
不要把这个密钥文件上传到任何公开位置。

> 只更新一端会导致解密失败（会被当作密码错误并计入防爆破次数），请服务端和客户端一起更新到 E2EE 版。

## 管理员指令（OP 权限等级 2）

| 指令 | 作用 |
|---|---|
| `/serverpassword ban <玩家>` | **封禁该玩家的机器码**并立即踢出 |
| `/serverpassword unban <玩家名 \| 64位哈希 \| type:hash>` | 按玩家名移除其全部组件记录，或按哈希移除单个组件 |
| `/serverpassword list` | 查看按玩家分组的硬件组件封禁列表 |

> 机器码在玩家首次上报密码时记录，所以要先让玩家进过一次。

> **机器码 v3 —— 按硬件组件封禁（参考 ACE 的多硬件源思路）**：Windows 上客户端用 PowerShell CIM 采集 CPU ProcessorId、主板/BIOS 序列号、SMBIOS UUID、硬盘/内存序列号、显卡 PNPDeviceID、Windows MachineGuid 和网卡 MAC，过滤 OEM 通用占位值（如 `To be filled by O.E.M.`、全 0 UUID）后，**每个组件值单独 SHA-256**，以 `v3;type=hash[,hash];...` 的形式上报。
> 服务器按组件保存封禁：`ban <玩家>` 会把他所有的强组件（board、bios、uuid、disk、memory、guid）都写入 `config/machinebans.txt`（每行 `<type> <sha256> <玩家名>`）；登录时 **任一强组件命中**即踢出（换一块硬盘 / 内存后其他组件仍会命中）。
> CPU ProcessorId、显卡 PNPDeviceID、网卡 MAC 容易同型号重复或被伪造，只上报、不参与封禁匹配。
> 首次查询约 1~3 秒，客户端启动时已后台预热。缺失 / 非法机器码直接踢出。旧版（v1 / v2）封禁记录不再匹配，需重新封禁。
> 多值硬件（多块硬盘 / 多条内存）按项分别哈希，换其中一块并不会让其他项失效。

## 工作流程

```
客户端点「加入服务器」
  → 弹出密码输入框（PasswordScreen）
  → 输入数字密码，点连接
  → 服务器随机选库，把库下发到客户端内存（LibrariesMessage/LibrariesPayload）
  → 客户端用该库加密密码 + 机器码并上报（PasswordMessage/PasswordPayload）
  → 客户端清空内存中的库
  → 服务器检查：
      ├─ 任一硬件组件命中封禁记录 → 踢出
      ├─ IP 在封禁列表 → 踢出
      ├─ 密码正确 → 放行
      ├─ 密码错误 → 踢出，累计错误
      └─ 5 秒未收到 → 踢出
```

## 构建

### NeoForge 1.21.1

见 `build.ps1`（需要先准备好 NeoForge 依赖与重映射后的客户端 jar）。

### Forge 1.20.1

```bash
cd serverpassword-1201
./gradlew build
```

产物在 `serverpassword-1201/build/libs/`。

## 密码库说明

| 库 | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 符号 | `)` | `!` | `@` | `#` | `$` | `%` | `^` | `&` | `*` | `(` |
| 2 拼音 | `ling` | `yi` | `er` | `san` | `si` | `wu` | `liu` | `qi` | `ba` | `jiu` |
| 3 qwerty | `q` | `w` | `e` | `r` | `t` | `y` | `u` | `i` | `o` | `p` |
| 4 数字 | `5` | `0` | `9` | `8` | `7` | `6` | `1` | `2` | `3` | `4` |

二号库使用最长匹配解码，`ling/liu`、`san/si` 不会冲突。

## 许可证

MIT
