param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$testBuild = Join-Path $PSScriptRoot 'build/preview-layout-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $testBuild 'platform'
$classBuild = Join-Path $testBuild 'classes'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$appSources = @('PreviewLayout.java','PreviewEditorLayout.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $platformJar -d $classBuild @appSources
if ($LASTEXITCODE -ne 0) { throw 'Preview layout compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/layout-platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources (Join-Path $PSScriptRoot 'tests/PreviewEditorLayoutTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Preview layout test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.PreviewEditorLayoutTests
if ($LASTEXITCODE -ne 0) { throw 'Preview layout tests failed' }
