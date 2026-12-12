param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$testBuild = Join-Path $PSScriptRoot 'build/filter-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $testBuild 'platform'
$classBuild = Join-Path $testBuild 'classes'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$appSources = @('PdfImageFilter.java','PdfFilterPainter.java','PdfPageSections.java','PdfSectionPainter.java','PageLayout.java','PageBody.java','MagnifierTarget.java','PdfSession.java','SharedResource.java','PdfTextSelection.java','MagnifierTile.java','PdfDetail.java','PdfThumbnailSession.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $platformJar -d $classBuild @appSources
if ($LASTEXITCODE -ne 0) { throw 'PDF filter compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/sections-platform'),(Join-Path $PSScriptRoot 'tests/pdfsession-platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
$stubSources += Join-Path $PSScriptRoot 'tests/magnifier-platform/android/graphics/RectF.java'
$testSources = @('PdfFilterTests.java','PdfSessionFilterTests.java','PdfTextSelectionTests.java') | ForEach-Object { Join-Path $PSScriptRoot ('tests/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources @testSources
if ($LASTEXITCODE -ne 0) { throw 'PDF filter test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.PdfFilterTests
if ($LASTEXITCODE -ne 0) { throw 'PDF filter tests failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.PdfSessionFilterTests
if ($LASTEXITCODE -ne 0) { throw 'PDF session filter tests failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.PdfTextSelectionTests
if ($LASTEXITCODE -ne 0) { throw 'PDF text selection tests failed' }
