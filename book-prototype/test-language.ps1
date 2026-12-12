param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
$output = Join-Path $PSScriptRoot 'build/language-tests'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$source = Join-Path $PSScriptRoot 'src/io/github/tachyonagnes/foldreader/Language.java'
$test = Join-Path $PSScriptRoot 'tests/LanguageTests.java'
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -d $output $source $test
if ($LASTEXITCODE -ne 0) { throw 'Language test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp $output io.github.tachyonagnes.foldreader.LanguageTests
if ($LASTEXITCODE -ne 0) { throw 'Language tests failed' }
