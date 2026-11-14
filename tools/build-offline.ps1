# =====================================================================
#  云台 SkyDeck 离线构建脚本
#
#  为什么有这个东西：
#    正常构建走 `gradlew build`（ForgeGradle 1.2）。但 ForgeGradle 插件要从
#    Maven 下载，机器没网时 wrapper 也拉不到 Gradle 5.6.4。本脚本用
#    ForgeGradle 已经落盘的 forgeSrc / srg / SpecialSource，直接用 JDK8
#    的 javac 编译，再按 mcp-srg.srg 重混淆成 SRG 名，产出可直接丢进
#    1.7.10 Forge 客户端运行的 jar。
#
#  用法：
#    powershell -ExecutionPolicy Bypass -File tools\build-offline.ps1
#    powershell -ExecutionPolicy Bypass -File tools\build-offline.ps1 -Version 1.1.1
# =====================================================================
param(
    [string]$JdkHome = 'C:\Program Files\Java\jdk1.8.0_202',
    [string]$GradleCache = (Join-Path $env:USERPROFILE '.gradle\caches'),
    [string]$Version = '1.1.0',
    [string]$McVersion = '1.7.10-10.13.4.1614-1.7.10'
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$out = Join-Path $project 'build-offline'

function Find-Jdk([string]$hint) {
    $candidates = @(
        $hint,
        $env:JAVA_HOME,
        'C:\Program Files\Java\jdk1.8.0_202',
        'C:\Program Files\Java\jdk8u492-b09',
        'C:\Program Files\Java\jdk1.8.0_202'
    )
    foreach ($c in $candidates) {
        if ($c -and (Test-Path (Join-Path $c 'bin\javac.exe'))) { return $c }
    }
    throw "找不到 JDK 8，请用 -JdkHome 指定"
}

$JdkHome = Find-Jdk $JdkHome
$javac = Join-Path $JdkHome 'bin\javac.exe'
$jar = Join-Path $JdkHome 'bin\jar.exe'
$java = Join-Path $JdkHome 'bin\java.exe'

$forgeDir = Join-Path $GradleCache "minecraft\net\minecraftforge\forge\$McVersion"
$forgeSrc = Join-Path $forgeDir "forgeSrc-$McVersion.jar"
$srg = Join-Path $forgeDir 'srgs\mcp-srg.srg'
$specialSource = Join-Path $GradleCache 'forge_gradle\maven_downloader\net\md-5\SpecialSource\1.8.3\SpecialSource-1.8.3-shaded.jar'

foreach ($p in @($forgeSrc, $srg, $specialSource)) {
    if (-not (Test-Path $p)) { throw "缺少构建依赖: $p" }
}

Write-Host "JDK        : $JdkHome"
Write-Host "forgeSrc   : $forgeSrc"
Write-Host "mcp-srg    : $srg"
Write-Host "版本       : $Version"

# ---------------- 清理 ----------------
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
$stubClasses = Join-Path $out 'stubs'
$classes = Join-Path $out 'classes'
$stage = Join-Path $out 'stage'
New-Item -ItemType Directory -Force -Path $stubClasses, $classes, $stage | Out-Null

# ---------------- 1. 编译 LWJGL 占位类 ----------------
$stubSources = Get-ChildItem (Join-Path $PSScriptRoot 'stubs') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& $javac -encoding UTF-8 -source 1.6 -target 1.6 -nowarn -d $stubClasses @stubSources
if ($LASTEXITCODE -ne 0) { throw '占位类编译失败' }

# ---------------- 2. 编译模组源码（MCP 名） ----------------
$sources = Get-ChildItem (Join-Path $project 'src\main\java') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$argFile = Join-Path $out 'sources.txt'
[System.IO.File]::WriteAllLines($argFile, [string[]]$sources, (New-Object System.Text.UTF8Encoding($false)))
& $javac -encoding UTF-8 -source 1.8 -target 1.8 -nowarn `
    -classpath "$forgeSrc;$stubClasses" -d $classes "@$argFile"
if ($LASTEXITCODE -ne 0) { throw '模组源码编译失败' }

# ---------------- 3. 重混淆 MCP -> SRG ----------------
$mcpJar = Join-Path $out 'mcp.jar'
& $jar cf $mcpJar -C $classes .
$reobfJar = Join-Path $out 'reobf.jar'
& $java -classpath "$specialSource;$forgeSrc" net.md_5.specialsource.SpecialSource `
    --live --in-jar $mcpJar --out-jar $reobfJar --srg-in $srg
if ($LASTEXITCODE -ne 0) { throw '重混淆失败' }

# ---------------- 4. 组装最终 jar ----------------
Push-Location $stage
& $jar xf $reobfJar
if ($LASTEXITCODE -ne 0) { Pop-Location; throw '解包重混淆 jar 失败' }
Pop-Location
Copy-Item (Join-Path $project 'src\main\resources\mcmod.info') (Join-Path $stage 'mcmod.info') -Force

$libs = Join-Path $project 'build\libs'
New-Item -ItemType Directory -Force -Path $libs | Out-Null
$finalJar = Join-Path $libs "skydeck-1.7.10-$Version.jar"
if (Test-Path $finalJar) { Remove-Item $finalJar -Force }
Push-Location $stage
& $jar cf $finalJar .
Pop-Location

if ($LASTEXITCODE -ne 0) { throw '打包失败' }
Write-Host ""
Write-Host "完成: $finalJar" -ForegroundColor Green
Write-Host ("大小: {0:N0} 字节" -f (Get-Item $finalJar).Length)
