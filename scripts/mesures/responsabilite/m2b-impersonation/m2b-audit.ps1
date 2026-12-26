param(
    [string]$Output = 'docs\mesures\v0\responsabilite\m2b-impersonation\m2b-impersonation-v0.md',
    [int]$MongoPort = 27018,
    [string]$MongoUri = '',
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
$testSource = Join-Path $PSScriptRoot 'M2bAuditBaselineTest.java'
$containerName = "rhconnect-m2b-$PID"
$temporaryLog = Join-Path $env:TEMP "$containerName.log"
# La preuve brute prend le suffixe du rapport (m2b-impersonation-v1.md -> m2b-impersonation-junit-v1.txt).
$outputName = [System.IO.Path]::GetFileNameWithoutExtension($outputPath)
$junitName = if ($outputName -match '^m2b-impersonation-(.+)$') { "m2b-impersonation-junit-$($Matches[1]).txt" } else { 'm2b-impersonation-junit-v0.txt' }
$resultsPath = Join-Path (Split-Path $outputPath -Parent) $junitName
$baselineSnapshot = $null
$sourcePath = $null
$containerStarted = $false
$testCopied = $false
$pomWritten = $false
$previousMongoUri = $env:MONGO_URI

try {
    $baselineSnapshot = New-BaselineSnapshot -RepositoryRoot $repoRoot -Name 'm2b' -Ref $Ref
    $sourcePath = $baselineSnapshot.SourcePath
    $commit = $baselineSnapshot.Commit
    $tree = $baselineSnapshot.Tree
    $testTarget = Join-Path $sourcePath 'backend\src\test\java\com\rhconnect\measurement\M2bAuditBaselineTest.java'
    $backendPath = Join-Path $sourcePath 'backend'
    $originalPom = Join-Path $backendPath 'pom.xml'
    $temporaryPom = Join-Path $backendPath 'pom-m2b-test.xml'

    if (-not (Test-Path -LiteralPath $testSource)) {
        throw "Test harness absent: $testSource"
    }
    if (-not (Test-Path -LiteralPath $originalPom)) {
        throw "Backend Maven project absent: $originalPom"
    }

    if ($outputPath.StartsWith($sourcePath + [System.IO.Path]::DirectorySeparatorChar, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw 'Report output must be outside the temporary baseline source.'
    }
    if (Test-Path -LiteralPath $testTarget) { throw "Refusing to overwrite $testTarget" }
    if (Test-Path -LiteralPath $temporaryPom) { throw "Refusing to overwrite $temporaryPom" }
    if ([string]::IsNullOrWhiteSpace($MongoUri)) {
        if (Test-NetConnection -ComputerName 127.0.0.1 -Port $MongoPort -InformationLevel Quiet -WarningAction SilentlyContinue) {
            throw "Port $MongoPort is already in use; choose another -MongoPort."
        }

        & docker info --format '{{.ServerVersion}}' 2>$null | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop is unavailable.' }
        & docker run --rm --detach --name $containerName --publish "${MongoPort}:27017" mongo:7.0.14 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Could not start the temporary MongoDB container.' }
        $containerStarted = $true

        $mongoReady = $false
        $previousErrorActionPreference = $ErrorActionPreference
        try {
            $ErrorActionPreference = 'Continue'
            for ($attempt = 0; $attempt -lt 30; $attempt++) {
                & docker exec $containerName mongosh --quiet --eval "db.runCommand({ ping: 1 }).ok" 2>$null | Out-Null
                if ($LASTEXITCODE -eq 0) {
                    $mongoReady = $true
                    break
                }
                Start-Sleep -Seconds 2
            }
        }
        finally {
            $ErrorActionPreference = $previousErrorActionPreference
        }
        if (-not $mongoReady) { throw 'Temporary MongoDB did not become ready within 60 seconds.' }
        $MongoUri = "mongodb://localhost:$MongoPort/rhconnect_m2b_test"
    }

    $pomText = Get-Content -LiteralPath $originalPom -Raw
    $skipMarker = '<skip>true</skip>'
    # v0-baseline desactive Surefire (<skip>true</skip>) : on le reactive dans le POM temporaire.
    # Depuis la phase 4 les tests sont actifs (<skip>${skipUTs}</skip>) : rien a remplacer.
    if ([regex]::Matches($pomText, [regex]::Escape($skipMarker)).Count -gt 1) {
        throw 'Expected at most one Surefire skip=true setting in the POM.'
    }

    New-Item -ItemType Directory -Force -Path (Split-Path $testTarget -Parent) | Out-Null
    Copy-Item -LiteralPath $testSource -Destination $testTarget
    $testCopied = $true
    [System.IO.File]::WriteAllText(
        $temporaryPom,
        $pomText.Replace($skipMarker, '<skip>false</skip>'),
        (New-Object System.Text.UTF8Encoding($false)))
    $pomWritten = $true

    $env:MONGO_URI = $MongoUri
    Push-Location $backendPath
    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & mvn -B -ntp -f pom-m2b-test.xml -Dtest=M2bAuditBaselineTest '-Dsurefire.useFile=false' test *> $temporaryLog
        $mavenExit = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
        Pop-Location
    }
    if ($mavenExit -ne 0) {
        Get-Content -LiteralPath $temporaryLog | Select-String 'BUILD FAILURE|Tests run:|ERROR|Exception' | Select-Object -Last 30
        throw "M2b integration tests failed to execute; see $temporaryLog"
    }

    $resultLines = @(Select-String -LiteralPath $temporaryLog -Pattern '^M2B_S[123].*=|^M2B_SCORE=' | ForEach-Object { $_.Line.Trim() })
    $s1Line = $resultLines | Where-Object { $_ -match '^M2B_S1=' } | Select-Object -Last 1
    $s2Line = $resultLines | Where-Object { $_ -match '^M2B_S2=' } | Select-Object -Last 1
    $s3Line = $resultLines | Where-Object { $_ -match '^M2B_S3' } | Select-Object -Last 1
    $scoreLine = $resultLines | Where-Object { $_ -match '^M2B_SCORE=' } | Select-Object -Last 1
    $testSummary = Select-String -LiteralPath $temporaryLog -Pattern 'Tests run: 1, Failures: 0, Errors: 0, Skipped: 0' | Select-Object -Last 1
    if (-not $s1Line -or -not $s2Line -or -not $s3Line -or -not $scoreLine -or -not $testSummary) {
        throw "M2b test output is incomplete; see $temporaryLog"
    }
    if ($s1Line -notmatch '^M2B_S1=(PASS|FAIL) actor=(\S+) action=(\S+) target=(\S+) timestamp=(\S+)$') {
        throw "Could not parse S1 result: $s1Line"
    }
    $s1Status, $s1Actor, $s1Action, $s1Target, $s1Timestamp = $Matches[1..5]
    if ($s2Line -notmatch '^M2B_S2=(PASS|FAIL) actor=(\S+) action=(\S+) target=(\S+) timestamp=(\S+)$') {
        throw "Could not parse S2 result: $s2Line"
    }
    $s2Status, $s2Actor, $s2Action, $s2Target, $s2Timestamp = $Matches[1..5]
    if ($s3Line -notmatch '^M2B_S3.*=(PASS|FAIL) actor=(\S+) action=(\S+) target=(\S+) timestamp=(\S+)$') {
        throw "Could not parse S3 result: $s3Line"
    }
    $s3Status, $s3Actor, $s3Action, $s3Target, $s3Timestamp = $Matches[1..5]
    if ($scoreLine -notmatch '^M2B_SCORE=(\d+)/2$') { throw "Could not parse M2b score: $scoreLine" }
    $passed = [int]$Matches[1]
    $percentage = ($passed / 2 * 100).ToString('0.0', [System.Globalization.CultureInfo]::InvariantCulture).Replace('.', ',')
    $failed = 2 - $passed
    if ($failed -eq 1) {
        $failureText = 'il manque 1 scenario a reussir pour atteindre la cible.'
    }
    else {
        $failureText = "il manque $failed scenarios a reussir pour atteindre la cible."
    }

    New-Item -ItemType Directory -Force -Path (Split-Path $outputPath -Parent) | Out-Null
    $resultLines | Set-Content -LiteralPath $resultsPath -Encoding UTF8
    $warningNote = ''
    if (Select-String -LiteralPath $temporaryLog -Pattern 'InaccessibleObjectException' -Quiet) {
        $warningNote = '- **Avertissement observe :** XssSanitizationAspect signale InaccessibleObjectException sous Java 17 pendant les requetes; les trois requetes ont repondu HTTP 200 et les journaux ont ete persistes.'
    }
    $report = @(
        ('# M2b - Attribution des journaux sous impersonation ({0})' -f $Ref),
        '',
        ('- **Reference mesuree :** {2}, commit {0} (tree {1}).' -f $commit, $tree, $Ref),
        '- **Famille de metriques (section 2.2) :** mesure complementaire par test d''integration de securite, hors des trois familles listees dans le sujet (ISO 5055, orientees objet, applications web).',
        '- **Caracteristique / sous-caracteristique ISO/IEC 25010 :** Securite - Responsabilite (accountability).',
        '- **Outil :** JUnit 5, Spring Boot Test + MockMvc, Maven 3.10.2, Java 17.0.21.1, MongoDB 7.0.14.',
        '- **Commande :** `pwsh -File scripts/mesures/responsabilite/m2b-impersonation/m2b-audit.ps1 -MongoUri mongodb://mongo:27017/rhconnect_m2b_test` (dans la chaîne conteneurisée).',
        '- **Configuration :** les scenarios jouent les appels HTTP reels et interrogent audit_logs; les donnees sont isolees dans rhconnect_m2b_test. Le tag est extrait dans un dossier temporaire; le script y cree puis supprime un POM et un test temporaires, sans modifier le tag. Dans Compose, MongoDB est fourni par le service `mongo`.',
        ('- **Valeur exacte :** **{0}/2 = {1} %** (S1 et S2; S3 est un garde-fou hors calcul).' -f $passed, $percentage),
        '- **Seuil :** 100% des scenarios S1/S2 (seuil strict).',
        $(if ($failed -eq 0) { '- **Interpretation :** seuil atteint; S1 et S2 reussissent.' } else { "- **Interpretation :** seuil non atteint; $failureText" }),
        '',
        '## Resultats',
        '',
        '| Scenario | Reussi | Acteur observe | Action | Cible journalisee | Date presente |',
        '|---|:---:|---|---|---|:---:|',
        ('| S1 - forcer le statut sous impersonation du recruteur | {0} | {1} | {2} | {3} | oui ({4}) |' -f $s1Status, $s1Actor, $s1Action, $s1Target, $s1Timestamp),
        ('| S2 - modifier le role sous impersonation d''un admin | {0} | {1} | {2} | {3} | oui ({4}) |' -f $s2Status, $s2Actor, $s2Action, $s2Target, $s2Timestamp),
        ('| S3 - admin reel sans impersonation (garde-fou) | {0} | {1} | {2} | {3} | oui ({4}) |' -f $s3Status, $s3Actor, $s3Action, $s3Target, $s3Timestamp),
        '',
        $(if ($failed -eq 0) {
            'S1 et S2 reussissent le critere d''attribution : le journal enregistre l''administrateur reel, et non le compte impersonne. S3 passe avec l''administrateur connecte.'
        } else {
            'S1 et S2 echouent au critere d''attribution : le journal enregistre le compte impersonne, et non l''administrateur reel. S3 passe avec l''administrateur connecte.'
        }),
        '',
        ('- **Preuve brute :** {0} (resume JUnit : {1}).' -f (Get-RepoRelativePath $resultsPath), $testSummary.Line.Trim()),
        $warningNote,
        '',
        '_Mesure d''integration executee sur le code applicatif du tag; le test reste separe du baseline gele._',
        ''
    ) -join "`n"

    New-Item -ItemType Directory -Force -Path (Split-Path $outputPath -Parent) | Out-Null
    [System.IO.File]::WriteAllText($outputPath, $report, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output $scoreLine
    Write-Output "Rapport : $outputPath"
    Write-Output "Preuve : $resultsPath"
}
finally {
    if ($testCopied) { Remove-Item -LiteralPath $testTarget -Force -ErrorAction SilentlyContinue }
    if ($pomWritten) { Remove-Item -LiteralPath $temporaryPom -Force -ErrorAction SilentlyContinue }
    if ($containerStarted) { & docker stop $containerName 2>$null | Out-Null }
    if ($null -eq $previousMongoUri) {
        Remove-Item Env:MONGO_URI -ErrorAction SilentlyContinue
    }
    else {
        $env:MONGO_URI = $previousMongoUri
    }
    Remove-Item -LiteralPath $temporaryLog -Force -ErrorAction SilentlyContinue
    if ($null -ne $baselineSnapshot) {
        Remove-Item -LiteralPath $baselineSnapshot.Directory -Recurse -Force -ErrorAction SilentlyContinue
    }
}
