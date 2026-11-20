param([string]$JavaHome = $env:JAVA_HOME, [string]$SdkRoot = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
if (-not $SdkRoot) { $SdkRoot = 'C:\Program Files (x86)\Android\android-sdk' }
$testBuild = Join-Path $PSScriptRoot 'build/library-tests'
$platformJar = Join-Path $SdkRoot 'platforms/android-35/android.jar'
$stubBuild = Join-Path $testBuild 'platform'
$classBuild = Join-Path $testBuild 'classes'
New-Item -ItemType Directory -Force -Path $stubBuild,$classBuild | Out-Null
$appSources = @('LibraryCatalog.java','LibraryStore.java','LibraryFiles.java','LibraryScan.java','LibraryImport.java','DocumentFiles.java','DocumentFormat.java','PagePairingPreferences.java','PageLayout.java','PageSettingsPreferences.java','PdfImageFilter.java','PdfFilterPreferences.java','PdfPageSections.java','PdfSectionsPreferences.java','TextReadingStyle.java','TextStylePreferences.java','LensGeometry.java','LensSizePreferences.java','FeedbackPreferences.java','HapticGate.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $platformJar -d $classBuild @appSources
if ($LASTEXITCODE -ne 0) { throw 'Library compilation failed' }
$stubSources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'tests/library-platform') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp ($classBuild + ';' + $platformJar) -d $stubBuild @stubSources (Join-Path $PSScriptRoot 'tests/LibraryTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Library test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($stubBuild + ';' + $classBuild + ';' + $platformJar) io.github.tachyonagnes.foldreader.LibraryTests
if ($LASTEXITCODE -ne 0) { throw 'Library tests failed' }
