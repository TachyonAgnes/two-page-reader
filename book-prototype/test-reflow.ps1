param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { $JavaHome = 'C:\Program Files (x86)\Android\openjdk\jdk-17.0.14' }
$classBuild = Join-Path $PSScriptRoot 'build/reflow-tests'
$markdownPath = Join-Path $PSScriptRoot 'third-party/commonmark/lib/*'
New-Item -ItemType Directory -Force -Path $classBuild | Out-Null
$sources = @('Language.java','DocumentFormat.java','TextSource.java','MarkdownHtml.java','ReflowPages.java','EpubText.java','EpubMarkup.java','TextReadingStyle.java') | ForEach-Object { Join-Path $PSScriptRoot ('src/io/github/tachyonagnes/foldreader/' + $_) }
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -cp $markdownPath -d $classBuild @sources (Join-Path $PSScriptRoot 'tests/ReflowTests.java')
if ($LASTEXITCODE -ne 0) { throw 'Reflow test compilation failed' }
& (Join-Path $JavaHome 'bin/java.exe') -ea -cp ($classBuild + ';' + $markdownPath) io.github.tachyonagnes.foldreader.ReflowTests
if ($LASTEXITCODE -ne 0) { throw 'Reflow tests failed' }
