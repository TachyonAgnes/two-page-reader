param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$renderBuild = Join-Path $PSScriptRoot 'build/render-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $renderBuild 'platform'
$classBuild = Join-Path $renderBuild 'classes'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$engineSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'third-party/pageflip/src') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
$appSources = @('SpreadState.java','CurlFrameSpec.java','SharedResource.java','LatestFrame.java','SafeRender.java','CurlSurface.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $platformJar -d $classBuild @engineSources @appSources (Join-Path $PSScriptRoot 'tests/engine/R.java')
if ($LASTEXITCODE -ne 0) { throw 'Render compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/render-platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources (Join-Path $PSScriptRoot 'tests/RenderFailureTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Render test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.RenderFailureTests
if ($LASTEXITCODE -ne 0) { throw 'Render tests failed' }
