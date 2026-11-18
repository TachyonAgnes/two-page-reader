param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$engineBuild = Join-Path $PSScriptRoot 'build/engine-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $engineBuild 'platform'
$classBuild = Join-Path $engineBuild 'classes'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$engineSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'third-party/pageflip/src') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $platformJar -d $classBuild @engineSources (Join-Path $PSScriptRoot 'tests/engine/R.java')
if ($LASTEXITCODE -ne 0) { throw 'Engine compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
$testSources = @('SpreadState.java','CurlFrameSpec.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources @testSources (Join-Path $PSScriptRoot 'tests/engine/CurlGeometryTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Geometry test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) com.eschao.android.widget.pageflip.CurlGeometryTests
if ($LASTEXITCODE -ne 0) { throw 'Geometry tests failed' }
