<#
手动构建脚本（不依赖 Gradle）。

需要先在 deps/ 下准备好：
  deps/mc-client.jar   已重映射为 Mojang 名称的 1.21.1 客户端 jar
  deps/mc-server.jar   已重映射为 Mojang 名称的 1.21.1 服务端 jar
  deps/libraries/      NeoForge 21.1.x 的 libraries 目录（含 neoforge-universal.jar、sponge-mixin 等）

用法：
  pwsh ./build.ps1
产物：
  build/libs/not-a-assword-1.0.0.jar
#>
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$deps = Join-Path $root 'deps'
$src  = Join-Path $root 'src\main\java'
$res  = Join-Path $root 'src\main\resources'
$out  = Join-Path $root 'build\classes'
$libs = Join-Path $root 'build\libs'
$jarPath = Join-Path $libs 'not-a-assword-1.0.0.jar'

if (!(Test-Path (Join-Path $deps 'mc-client.jar'))) { throw "缺少 deps/mc-client.jar" }
if (!(Test-Path (Join-Path $deps 'mc-server.jar'))) { throw "缺少 deps/mc-server.jar" }

New-Item -ItemType Directory -Force -Path $out, $libs | Out-Null
Remove-Item (Join-Path $out '*') -Recurse -Force -ErrorAction SilentlyContinue

$cp = @(
    (Resolve-Path (Join-Path $deps 'mc-client.jar')).Path
    (Resolve-Path (Join-Path $deps 'mc-server.jar')).Path
)
$cp += Get-ChildItem (Join-Path $deps 'libraries') -Recurse -Filter *.jar | ForEach-Object { $_.FullName }
$cpStr = ($cp | Select-Object -Unique) -join ';'

$files = Get-ChildItem $src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -nowarn -proc:none -cp $cpStr -d $out $files
if ($LASTEXITCODE -ne 0) { throw "javac 失败" }

# MixinConfigs 清单
$mf = Join-Path $root 'build\MANIFEST.MF'
"Manifest-Version: 1.0`r`nMixinConfigs: serverpassword.mixins.json`r`n" | Set-Content $mf -NoNewline -Encoding ASCII

Remove-Item $jarPath -Force -ErrorAction SilentlyContinue
& jar cfm $jarPath $mf -C $out . -C $res .
if ($LASTEXITCODE -ne 0) { throw "打包失败" }

Write-Host "构建完成: $jarPath"
