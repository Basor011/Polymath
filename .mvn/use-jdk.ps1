# Pronađi JDK 21, uključujući JDK koji je IntelliJ preuzeo u korisnički folder.
function Test-ProjectJdk([string]$Candidate) {
    if (-not $Candidate) { return $false }
    $release = Join-Path $Candidate 'release'
    $compiler = Join-Path $Candidate 'bin\javac.exe'
    if (-not (Test-Path -LiteralPath $release) -or -not (Test-Path -LiteralPath $compiler)) {
        return $false
    }
    return [bool](Select-String -LiteralPath $release -Pattern '^JAVA_VERSION="21(?:\.|"|\+)' -Quiet)
}

$jdkCandidates = @($env:JAVA_HOME)
$jdkFolders = @(
    (Join-Path $PSScriptRoot '..\..\.tools\jdk21'),
    (Join-Path $PSScriptRoot '..\..\..\.tools\jdk21'),
    (Join-Path $env:USERPROFILE '.jdks'),
    (Join-Path $env:ProgramFiles 'Eclipse Adoptium'),
    (Join-Path $env:ProgramFiles 'Amazon Corretto'),
    (Join-Path $env:ProgramFiles 'Java')
)
foreach ($jdkFolder in $jdkFolders) {
    if (Test-Path -LiteralPath $jdkFolder) {
        $jdkCandidates += Get-ChildItem -LiteralPath $jdkFolder -Directory |
                Sort-Object Name -Descending | Select-Object -ExpandProperty FullName
    }
}
$systemCompiler = Get-Command javac.exe -ErrorAction SilentlyContinue
if ($systemCompiler) {
    $jdkCandidates += Split-Path (Split-Path $systemCompiler.Source -Parent) -Parent
}
$projectJdk = $jdkCandidates | Where-Object { Test-ProjectJdk $_ } | Select-Object -First 1
if (-not $projectJdk) {
    throw 'Potreban je JDK 21. U IntelliJ-u otvori .sdkmanrc i izaberi Download JDK, ili Project Structure > Project SDK > Download JDK > 21. Zatim ponovo pokreni skriptu.'
}
$env:JAVA_HOME = (Resolve-Path -LiteralPath $projectJdk).Path
