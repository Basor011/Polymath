param(
    [ValidateSet('test', 'gui', 'cli')]
    [string]$Task = 'gui',
    [ValidateSet('consume', 'regex', 'none')]
    [string]$Lexer = 'consume',
    [string]$File = 'src/main/resources/examples/01-osnovni.mc'
)

$portable = Join-Path $PSScriptRoot '..\.tools'
if (-not (Test-Path -LiteralPath $portable)) {
    $portable = Join-Path $PSScriptRoot '..\..\.tools'
}
. (Join-Path $PSScriptRoot '.mvn\use-jdk.ps1')
$maven = Join-Path $PSScriptRoot 'mvnw.cmd'
$mavenArgs = @()
$repo = Join-Path $portable 'm2'
if (Test-Path -LiteralPath $repo) { $mavenArgs += "-Dmaven.repo.local=$repo" }
$javaOptions = '-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
if ($env:JAVA_TOOL_OPTIONS) { $javaOptions = $env:JAVA_TOOL_OPTIONS + ' ' + $javaOptions }
$env:JAVA_TOOL_OPTIONS = $javaOptions

if ($Task -eq 'gui') {
    $mavenArgs += 'javafx:run'
} elseif ($Task -eq 'test') {
    $mavenArgs += 'test'
} else {
    $mavenArgs += @('compile', 'exec:java', '-Dexec.mainClass=raf.pp.Main',
        "-Dexec.args=--cli `"$File`" $Lexer")
}
Push-Location $PSScriptRoot
try {
    & $maven @mavenArgs
    if ($LASTEXITCODE -ne 0) { throw "Maven se završio greškom: $LASTEXITCODE" }
} finally { Pop-Location }
