param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$testBuild = Join-Path $PSScriptRoot 'build/reflow-session-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $testBuild 'platform'
$classBuild = Join-Path $testBuild 'classes'
$markdownPath = Join-Path $PSScriptRoot 'third-party/commonmark/lib/*'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$appSources = @('Language.java','DocumentFormat.java','TextSource.java','MarkdownHtml.java','ReflowPages.java','EpubText.java','EpubMarkup.java','ReflowSession.java','ReflowDetail.java','AnnotationStore.java','MagnifierTile.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($platformJar + ';' + $markdownPath) -d $classBuild @appSources
if ($LASTEXITCODE -ne 0) { throw 'Reflow session compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/reflow-platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources (Join-Path $PSScriptRoot 'tests/ReflowSessionTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Reflow session test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar + ';' + $markdownPath) io.github.tachyonagnes.foldreader.ReflowSessionTests
if ($LASTEXITCODE -ne 0) { throw 'Reflow session tests failed' }
