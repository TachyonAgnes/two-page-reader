param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
$testBuild = Join-Path $PSScriptRoot 'build/tests'
New-Item -ItemType Directory -Force -Path $testBuild | Out-Null
$coreFiles = @(@('SpreadState.java', 'DocumentFiles.java', 'PageLayout.java', 'TurnDrag.java', 'CurlFrameSpec.java', 'SharedResource.java', 'LatestFrame.java', 'SafeRender.java', 'ReadyGate.java', 'PageScrub.java', 'JumpHistory.java', 'PagePreviewState.java', 'PdfPageSections.java', 'DetailViewport.java', 'PageSnapshot.java', 'MagnifierPages.java', 'MagnifierResolution.java', 'MagnifierTarget.java', 'PageBody.java', 'LensGeometry.java', 'SplitViewport.java', 'PreviewLayout.java') | ForEach-Object {
    $candidate = Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_)
    if (Test-Path -LiteralPath $candidate) { $candidate }
})
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -d $testBuild @coreFiles (Join-Path $PSScriptRoot 'tests/CoreTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -cp $testBuild io.github.tachyonagnes.foldreader.CoreTests
if ($LASTEXITCODE -ne 0) { throw 'Core tests failed' }
