# Not a assword

> 一个给 NeoForge 服务器用的「连接密码 + 防爆破封禁」模组。
>
> 服务端显示名 **For the password**，客户端显示名 **Not a assword**（同一个 modId `serverpassword`）。

## 功能

- **连接前弹出密码框**：点「加入服务器」时先输入密码，输对方可连接。
- **密码只能是数字 0-9**。
- **多密码库 + 传输加密**：加密库通过代换表把数字映射成字符/拼音/字母，网络上传输的是密文。
- **密码库不落客户端磁盘**：库由服务器连接时下发到客户端内存，密码发出后立即清空。
- **每次连接随机选库**：服务器在每次连接随机选一个库，客户端用同一个库加密。
- **防爆破封禁**：同一 IP 连续错误 10 次封禁 10 分钟，25 次封禁 10 小时。
- **没装模组会踢出**：5 秒内没收到密码的客户端会被踢。

## 安装

1. 服务端放 `For the password.jar` 到 `mods/`
2. 客户端放 `Not a assword.jar` 到 `mods/`
3. 首次启动后生成配置文件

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

### 客户端

客户端**不需要**库文件；只需要在 `config/serverpassword.txt` 填同一个数字密码（或者进游戏后 `/serverpassword 密码` 设置）。

## 工作流程

```
客户端点「加入服务器」
  → 弹出密码输入框（PasswordScreen）
  → 输入数字密码，点连接
  → 服务器随机选库，把库下发到客户端内存（LibrariesPayload）
  → 客户端用该库加密密码并上报（PasswordPayload）
  → 客户端清空内存中的库
  → 服务器解密比对：
      ├─ 正确 → 放行
      ├─ 错误 → 踢出，累计错误
      └─ 5 秒未收到 → 踢出
```

## 构建

本模组依赖 NeoForge 1.21.1。

### 方式 A：Gradle（推荐）

```bash
./gradlew build
```

产物在 `build/libs/`。

### 方式 B：手动 javac

见 `build.ps1`（需要先准备好 NeoForge 依赖与重映射后的客户端 jar）。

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
