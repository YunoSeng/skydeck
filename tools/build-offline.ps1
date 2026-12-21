# Windows fallback using a populated ForgeGradle 1.2 cache.
[CmdletBinding()]
param(
    [Parameter(Position=0)][string]$JdkHome = $env:JAVA_HOME,
    [Parameter(Position=1)][string]$Version,
    [string]$GradleCache,
    [string]$LwjglJar,
    [string]$McVersion = '1.7.10-10.13.4.1614-1.7.10'
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$utf8 = New-Object System.Text.UTF8Encoding($false)
$props = Get-Content -LiteralPath (Join-Path $project 'gradle.properties') -Raw | ConvertFrom-StringData
if (!$Version) { $Version = $props.modVersion }
if ($Version -ne $props.modVersion -or $Version -notmatch '^[0-9][0-9a-zA-Z.+-]*$') {
    throw 'Set the release version in gradle.properties (modVersion).'
}
if (!$GradleCache) {
    $gradleHome = $env:GRADLE_USER_HOME
    if (!$gradleHome) { $gradleHome = Join-Path $env:USERPROFILE '.gradle' }
    $GradleCache = Join-Path $gradleHome 'caches'
}
if (!$JdkHome -or !(Test-Path -LiteralPath (Join-Path $JdkHome 'bin\javac.exe'))) {
    throw 'Set JAVA_HOME or pass -JdkHome with the path to JDK 8.'
}
$javac = Join-Path $JdkHome 'bin\javac.exe'
$jar = Join-Path $JdkHome 'bin\jar.exe'
$java = Join-Path $JdkHome 'bin\java.exe'
if (!(Select-String -LiteralPath (Join-Path $JdkHome 'release') -Pattern '^JAVA_VERSION="1\.8\.')) {
    throw 'This build requires JDK 8.'
}

$forgeDir = Join-Path $GradleCache "minecraft\net\minecraftforge\forge\$McVersion"
$forgeSrc = Join-Path $forgeDir "forgeSrc-$McVersion.jar"
$srg = Join-Path $forgeDir 'srgs\mcp-srg.srg'
$specialSource = Join-Path $GradleCache 'forge_gradle\maven_downloader\net\md-5\SpecialSource\1.8.3\SpecialSource-1.8.3-shaded.jar'
if (!$LwjglJar) {
    $lwjglRoot = Join-Path $GradleCache 'modules-2\files-2.1\org.lwjgl.lwjgl\lwjgl\2.9.1'
    $LwjglJar = Get-ChildItem -LiteralPath $lwjglRoot -Filter 'lwjgl-2.9.1.jar' -File -Recurse -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
    if (!$LwjglJar) { throw 'Pass -LwjglJar with the path to lwjgl-2.9.1.jar.' }
}
foreach ($p in @($forgeSrc, $srg, $specialSource, $LwjglJar)) {
    if (!(Test-Path -LiteralPath $p -PathType Leaf)) { throw "Missing dependency: $p" }
}

# Always compile in a new directory so stale classes cannot enter the jar.
$workRoot = Join-Path $project 'build-offline'
$out = Join-Path $workRoot ([guid]::NewGuid().ToString('N'))
$classes = Join-Path $out 'classes'
$libs = Join-Path $project 'build\libs'
New-Item -ItemType Directory -Force -Path $classes, $libs | Out-Null
try {
    $srcDir = Join-Path $project 'src\main\java'
    $sources = Get-ChildItem -LiteralPath $srcDir -Recurse -Filter '*.java' -File | ForEach-Object {
        if ($_.Name -eq 'SkyDeckMod.java') {
            $generated = Join-Path $out $_.Name
            $code = [IO.File]::ReadAllText($_.FullName).Replace('@VERSION@', $Version)
            [IO.File]::WriteAllText($generated, $code, $utf8)
            $generated
        } else {
            $_.FullName
        }
    }
    & $javac -encoding UTF-8 -source 1.8 -target 1.8 -classpath "$forgeSrc;$LwjglJar" -d $classes @sources
    if ($LASTEXITCODE) { throw 'javac failed' }

    $metadata = [IO.File]::ReadAllText((Join-Path $project 'src\main\resources\mcmod.info'))
    # Match Gradle's EscapeUnicode filter for Forge's default-charset JSON reader.
    $metadata = [regex]::Replace($metadata.Replace('${version}', $Version), '[^\x00-\x7F]', {
        param($character)
        '\u{0:x4}' -f [int][char]$character.Value
    })
    [IO.File]::WriteAllText((Join-Path $classes 'mcmod.info'), $metadata, $utf8)
    Copy-Item -LiteralPath (Join-Path $project 'LICENSE') -Destination $classes
    $mcp = Join-Path $out 'mcp.jar'
    $srgJar = Join-Path $out "skydeck-1.7.10-$Version.jar"
    & $jar cf $mcp -C $classes .
    if ($LASTEXITCODE) { throw 'jar failed' }
    & $java -classpath "$specialSource;$forgeSrc;$LwjglJar" net.md_5.specialsource.SpecialSource --live --in-jar $mcp --out-jar $srgJar --srg-in $srg
    if ($LASTEXITCODE) { throw 'SpecialSource failed' }
    Copy-Item -LiteralPath $srgJar -Destination $libs -Force
    Write-Host "Built $(Join-Path $libs (Split-Path -Leaf $srgJar))"
} finally {
    $resolved = (Resolve-Path -LiteralPath $out).Path
    if ((Split-Path -Parent $resolved) -eq $workRoot -and (Split-Path -Leaf $resolved) -match '^[0-9a-f]{32}$') {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
