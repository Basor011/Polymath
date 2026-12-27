param(
    [Parameter(Mandatory = $true)]
    [string]$Source,
    [string]$OutDir = (Join-Path $PSScriptRoot '..\target\jasmin')
)

. (Join-Path $PSScriptRoot '..\.mvn\use-jdk.ps1')
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'

$jasmin = Join-Path $PSScriptRoot 'jasmin-3.0.3.jar'
$cup = Join-Path $PSScriptRoot 'java_cup-0.9.2.jar'
$sourceFile = (Resolve-Path -LiteralPath $Source).Path
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

& $java -cp "$jasmin;$cup" jasmin.Main -d $OutDir $sourceFile
if ($LASTEXITCODE -ne 0) { throw "Jasmin se završio greškom: $LASTEXITCODE" }
