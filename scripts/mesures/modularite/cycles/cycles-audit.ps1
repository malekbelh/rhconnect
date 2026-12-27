param(
    [string]$Output = 'docs\mesures\v0\modularite\cycles\cycles-archunit-v0.md',
    [string]$Results = 'docs\mesures\v0\modularite\cycles\cycles-archunit-junit-v0.txt',
    [string]$Ref = 'v0-baseline'
)
# Hors v0-baseline, la sortie doit etre donnee : le rapport v0 de la phase 2 ne doit pas etre ecrase.
if ($Ref -ne 'v0-baseline' -and -not $PSBoundParameters.ContainsKey('Output')) {
    throw "-Output est obligatoire quand -Ref n'est pas v0-baseline."
}

$ErrorActionPreference = 'Stop'
$repoRoot = (& git -C $PSScriptRoot rev-parse --show-toplevel).Trim()
if ($LASTEXITCODE -ne 0 -or -not $repoRoot) { throw 'Unable to locate the repository root.' }
. (Join-Path $PSScriptRoot '..\..\prepare-baseline.ps1')

function Resolve-RepoPath([string]$Path) {
    if ([System.IO.Path]::IsPathRooted($Path)) {
        return [System.IO.Path]::GetFullPath($Path)
    }
    return [System.IO.Path]::GetFullPath((Join-Path $repoRoot $Path))
}

# Chemin relatif au dépôt, avec des /, pour le citer dans le rapport.
function Get-RepoRelativePath([string]$FullPath) {
    $root = [System.IO.Path]::GetFullPath($repoRoot).TrimEnd('\', '/')
    if ($FullPath.StartsWith($root, [System.StringComparison]::OrdinalIgnoreCase)) {
        return $FullPath.Substring($root.Length).TrimStart('\', '/').Replace('\', '/')
    }
    return $FullPath.Replace('\', '/')
}

$outputPath = Resolve-RepoPath $Output
$resultsPath = Resolve-RepoPath $Results
$testSource = Join-Path $PSScriptRoot 'CyclesAuditBaselineTest.java'
$temporaryLog = Join-Path $env:TEMP "rhconnect-cycles-$PID.log"
$baselineSnapshot = $null
$sourcePath = $null
$testCopied = $false
$pomWritten = $false
$archUnitVersion = '1.4.1'

try {
    $baselineSnapshot = New-BaselineSnapshot -RepositoryRoot $repoRoot -Name 'cycles' -Ref $Ref
    $sourcePath = $baselineSnapshot.SourcePath
    $commit = $baselineSnapshot.Commit
    $tree = $baselineSnapshot.Tree
    $testTarget = Join-Path $sourcePath 'backend\src\test\java\com\rhconnect\measurement\CyclesAuditBaselineTest.java'
    $backendPath = Join-Path $sourcePath 'backend'
    $originalPom = Join-Path $backendPath 'pom.xml'
    $temporaryPom = Join-Path $backendPath 'pom-cycles-test.xml'

    if (-not (Test-Path -LiteralPath $testSource)) {
        throw "Test harness absent: $testSource"
    }
    if (-not (Test-Path -LiteralPath $originalPom)) {
        throw "Backend Maven project absent: $originalPom"
    }

    foreach ($destination in @($outputPath, $resultsPath)) {
        if ($destination.StartsWith($sourcePath + [System.IO.Path]::DirectorySeparatorChar, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw 'Measurement outputs must be outside the temporary baseline source.'
        }
    }
    if (Test-Path -LiteralPath $testTarget) { throw "Refusing to overwrite $testTarget" }
    if (Test-Path -LiteralPath $temporaryPom) { throw "Refusing to overwrite $temporaryPom" }

    $pomText = Get-Content -LiteralPath $originalPom -Raw
    $skipMarker = '<skip>true</skip>'
    $dependenciesMarker = '</dependencies>'
    # v0-baseline desactive Surefire (<skip>true</skip>) : on le reactive dans le POM temporaire.
    # Depuis la phase 4 les tests sont actifs (<skip>${skipUTs}</skip>) : rien a remplacer.
    if ([regex]::Matches($pomText, [regex]::Escape($skipMarker)).Count -gt 1) {
        throw 'Expected at most one Surefire skip=true setting in the POM.'
    }
    if ([regex]::Matches($pomText, [regex]::Escape($dependenciesMarker)).Count -ne 1) {
        throw 'Expected exactly one dependencies section in the frozen POM.'
    }

    $archUnitDependency = @"
    <dependency>
        <groupId>com.tngtech.archunit</groupId>
        <artifactId>archunit</artifactId>
        <version>$archUnitVersion</version>
        <scope>test</scope>
    </dependency>
"@
    $temporaryPomText = $pomText.Replace($skipMarker, '<skip>false</skip>')
    $temporaryPomText = $temporaryPomText.Replace($dependenciesMarker, "$archUnitDependency`r`n    $dependenciesMarker")

    New-Item -ItemType Directory -Force -Path (Split-Path $testTarget -Parent) | Out-Null
    Copy-Item -LiteralPath $testSource -Destination $testTarget
    $testCopied = $true
    [System.IO.File]::WriteAllText(
        $temporaryPom,
        $temporaryPomText,
        (New-Object System.Text.UTF8Encoding($false)))
    $pomWritten = $true

    Push-Location $backendPath
    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & mvn -B -ntp -f pom-cycles-test.xml '-Dtest=CyclesAuditBaselineTest' '-Dsurefire.useFile=false' test *> $temporaryLog
        $mavenExit = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
        Pop-Location
    }

    if ($mavenExit -ne 0) {
        Get-Content -LiteralPath $temporaryLog | Select-String 'BUILD FAILURE|Tests run:|ERROR|Exception' | Select-Object -Last 30
        throw "ArchUnit measurement did not execute successfully; see $temporaryLog"
    }

    $measurementLines = @(Select-String -LiteralPath $temporaryLog -Pattern '^CYCLES_(PACKAGES|CLASSES|RESULT|FINDINGS)=|^CYCLE_DETAIL=' |
        ForEach-Object { $_.Line.Trim() })
    $packagesLine = $measurementLines | Where-Object { $_ -match '^CYCLES_PACKAGES=' } | Select-Object -Last 1
    $classesLine = $measurementLines | Where-Object { $_ -match '^CYCLES_CLASSES=' } | Select-Object -Last 1
    $resultLine = $measurementLines | Where-Object { $_ -match '^CYCLES_RESULT=' } | Select-Object -Last 1
    $findingsLine = $measurementLines | Where-Object { $_ -match '^CYCLES_FINDINGS=' } | Select-Object -Last 1
    $testSummary = Select-String -LiteralPath $temporaryLog -Pattern 'Tests run: 1, Failures: 0, Errors: 0, Skipped: 0' | Select-Object -Last 1
    if (-not $packagesLine -or -not $classesLine -or -not $resultLine -or -not $findingsLine -or -not $testSummary) {
        throw "ArchUnit output is incomplete; see $temporaryLog"
    }
    if ($packagesLine -notmatch '^CYCLES_PACKAGES=(\d+)$') { throw "Could not parse package count: $packagesLine" }
    $packageCount = [int]$Matches[1]
    if ($packageCount -ne 13) { throw "Expected 13 direct packages, found $packageCount." }
    if ($classesLine -notmatch '^CYCLES_CLASSES=(\d+)$') { throw "Could not parse class count: $classesLine" }
    $classCount = [int]$Matches[1]
    if ($resultLine -notmatch '^CYCLES_RESULT=(PASS|FAIL)$') { throw "Could not parse ArchUnit result: $resultLine" }
    $ruleStatus = $Matches[1]
    if ($findingsLine -notmatch '^CYCLES_FINDINGS=(\d+)$') { throw "Could not parse cycle count: $findingsLine" }
    $cycleCount = [int]$Matches[1]
    if (($ruleStatus -eq 'PASS') -ne ($cycleCount -eq 0)) {
        throw 'ArchUnit rule status and reported cycle count disagree.'
    }
    $detailLines = @($measurementLines | Where-Object { $_ -like 'CYCLE_DETAIL=*' })
    if ($detailLines.Count -ne $cycleCount) {
        throw "Expected $cycleCount cycle details, found $($detailLines.Count)."
    }

    New-Item -ItemType Directory -Force -Path (Split-Path $outputPath -Parent) | Out-Null
    New-Item -ItemType Directory -Force -Path (Split-Path $resultsPath -Parent) | Out-Null
    $measurementLines | Set-Content -LiteralPath $resultsPath -Encoding UTF8
    $cycleLabel = if ($cycleCount -eq 1) { 'cycle' } else { 'cycles' }
    $interpretation = if ($cycleCount -eq 0) {
        'Le seuil de zero cycle est respecte.'
    }
    else {
        "Le seuil de zero cycle n est pas respecte : ArchUnit signale $cycleCount $cycleLabel inter-packages."
    }
    $report = @(
        ('# Cycles entre packages - {0}' -f $Ref),
        '',
        ('- **Reference mesuree :** `{2}`, commit `{0}`, tree `{1}`.' -f $commit, $tree, $Ref),
        '- **Famille :** Maintenabilite - Modularite (dependances entre packages).',
        ('- **Outil :** ArchUnit {0}, regle `slices().should().beFreeOfCycles()`; JUnit 5.' -f $archUnitVersion),
        '- **Perimetre :** classes compilees sous `target/classes`; 13 packages directs de `com.rhconnect`, sous-packages regroupes dans leur package parent; package racine exclu par le pattern `com.rhconnect.(*)..`.',
        '- **Commande :** `powershell -ExecutionPolicy Bypass -File scripts\mesures\modularite\cycles\cycles-audit.ps1` (depuis la racine du depot).',
        ('- **Configuration :** le test mesure {0} classes dans la copie temporaire de `v0-baseline`; ArchUnit est ajoute uniquement au POM temporaire, car le POM baseline desactive Surefire (`<skip>true</skip>`).' -f $classCount),
        ('- **Valeur exacte :** **{0} {1} inter-packages**.' -f $cycleCount, $cycleLabel),
        '- **Seuil :** 0 cycle inter-packages (**provisoire**, a confirmer).',
        ('- **Interpretation :** {0}' -f $interpretation),
        ('- **Preuve brute :** `{0}` (resume JUnit : {1}).' -f (Get-RepoRelativePath $resultsPath), $testSummary.Line.Trim()),
        '',
        '## Cycles detectes',
        ''
    )
    if ($cycleCount -eq 0) {
        $report += 'Aucun cycle detecte.'
    }
    else {
        foreach ($detail in $detailLines) {
            $report += ('- {0}' -f $detail.Substring('CYCLE_DETAIL='.Length))
        }
    }
    $report += ''

    [System.IO.File]::WriteAllText($outputPath, ($report -join "`n"), (New-Object System.Text.UTF8Encoding($false)))
    Write-Output ("CYCLES_PACKAGES={0} CYCLES_CLASSES={1} CYCLES_FINDINGS={2} RESULT={3}" -f $packageCount, $classCount, $cycleCount, $ruleStatus)
    Write-Output "Rapport : $outputPath"
    Write-Output "Preuve : $resultsPath"
}
finally {
    if ($testCopied) { Remove-Item -LiteralPath $testTarget -Force -ErrorAction SilentlyContinue }
    if ($pomWritten) { Remove-Item -LiteralPath $temporaryPom -Force -ErrorAction SilentlyContinue }
    Remove-Item -LiteralPath $temporaryLog -Force -ErrorAction SilentlyContinue
    if ($null -ne $baselineSnapshot) {
        Remove-Item -LiteralPath $baselineSnapshot.Directory -Recurse -Force -ErrorAction SilentlyContinue
    }
}
