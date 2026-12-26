param(
    [string]$Output = 'docs\mesures\v0\modularite\cbo\cbo-ckjm-v0.md',
    [string]$CsvOutput = 'docs\mesures\v0\modularite\cbo\cbo-ckjm-v0.csv',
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
$csvPath = Resolve-RepoPath $CsvOutput
$temporaryDirectory = Join-Path $env:TEMP "rhconnect-ckjm-$PID"
$temporaryPom = Join-Path $temporaryDirectory 'pom.xml'
$ckjmClasspathFile = Join-Path $temporaryDirectory 'ckjm-classpath.txt'
$backendClasspathFile = Join-Path $temporaryDirectory 'backend-classpath.txt'
$classListFile = Join-Path $temporaryDirectory 'classes.txt'
$toolOutputFile = Join-Path $temporaryDirectory 'ckjm-output.txt'
$ckjmVersion = '2.11'
$expectedJarHash = 'F214CDB3E8B2D03247DD7483DE7B557D692C6F7FABEF8D3BFC7CA88A9C5443AF'
$baselineSnapshot = $null
$sourcePath = $null

try {
    $baselineSnapshot = New-BaselineSnapshot -RepositoryRoot $repoRoot -Name 'cbo' -Ref $Ref
    $sourcePath = $baselineSnapshot.SourcePath
    $backendPath = Join-Path $sourcePath 'backend'
    $commit = $baselineSnapshot.Commit
    $tree = $baselineSnapshot.Tree

    if (-not (Test-Path -LiteralPath (Join-Path $backendPath 'pom.xml'))) {
        throw "Backend Maven project absent: $backendPath"
    }

    foreach ($destination in @($outputPath, $csvPath)) {
        if ($destination.StartsWith($sourcePath + [System.IO.Path]::DirectorySeparatorChar, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw 'Measurement outputs must be outside the temporary baseline source.'
        }
    }

    New-Item -ItemType Directory -Force -Path $temporaryDirectory | Out-Null

    $temporaryPomText = @'
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>local.measurement</groupId>
  <artifactId>ckjm-runner</artifactId>
  <version>1.0.0</version>
  <dependencies>
    <dependency>
      <groupId>gr.spinellis.ckjm</groupId>
      <artifactId>ckjm_ext</artifactId>
      <version>2.11</version>
    </dependency>
    <dependency>
      <groupId>org.apache.bcel</groupId>
      <artifactId>bcel</artifactId>
      <version>6.14.1</version>
    </dependency>
    <dependency>
      <groupId>org.apache.ant</groupId>
      <artifactId>ant</artifactId>
      <version>1.10.18</version>
    </dependency>
    <dependency>
      <groupId>org.apache.commons</groupId>
      <artifactId>commons-math3</artifactId>
      <version>3.6.1</version>
    </dependency>
  </dependencies>
</project>
'@
    [System.IO.File]::WriteAllText(
        $temporaryPom,
        $temporaryPomText,
        (New-Object System.Text.UTF8Encoding($false)))

    Write-Output 'Building the frozen baseline classes...'
    & mvn -B -ntp -f (Join-Path $backendPath 'pom.xml') '-Dmaven.test.skip=true' package
    if ($LASTEXITCODE -ne 0) { throw 'Baseline compilation failed.' }

    $dependencyPlugin = 'org.apache.maven.plugins:maven-dependency-plugin:3.11.0:build-classpath'
    Write-Output 'Resolving CKJM Extended and baseline runtime dependencies...'
    & mvn -B -ntp -f $temporaryPom $dependencyPlugin "-Dmdep.outputFile=$ckjmClasspathFile"
    if ($LASTEXITCODE -ne 0) { throw 'Unable to resolve CKJM Extended dependencies.' }
    & mvn -B -ntp -f (Join-Path $backendPath 'pom.xml') $dependencyPlugin "-Dmdep.outputFile=$backendClasspathFile" '-DincludeScope=runtime'
    if ($LASTEXITCODE -ne 0) { throw 'Unable to resolve backend runtime dependencies.' }

    $ckjmClasspath = [System.IO.File]::ReadAllText($ckjmClasspathFile).Trim()
    $backendClasspath = [System.IO.File]::ReadAllText($backendClasspathFile).Trim()
    $ckjmJar = @($ckjmClasspath -split [regex]::Escape([System.IO.Path]::PathSeparator) |
        Where-Object { [System.IO.Path]::GetFileName($_) -eq "ckjm_ext-$ckjmVersion.jar" } |
        Select-Object -First 1)
    if ($ckjmJar.Count -ne 1 -or -not (Test-Path -LiteralPath $ckjmJar[0])) {
        throw "Could not locate CKJM Extended $ckjmVersion in the resolved classpath."
    }
    $actualJarHash = (Get-FileHash -LiteralPath $ckjmJar[0] -Algorithm SHA256).Hash
    if ($actualJarHash -ne $expectedJarHash) {
        throw "Unexpected CKJM Extended jar hash: $actualJarHash"
    }

    $classesRoot = Join-Path $backendPath 'target\classes\com\rhconnect'
    $classFiles = @(Get-ChildItem -LiteralPath $classesRoot -Recurse -Filter '*.class' | Sort-Object FullName)
    if ($classFiles.Count -eq 0) { throw "No compiled com.rhconnect classes found under $classesRoot" }
    [System.IO.File]::WriteAllLines(
        $classListFile,
        # Barres obliques : chemins identiques sous Windows et Linux pour CKJM.
        [string[]]@($classFiles | ForEach-Object { $_.FullName.Replace([char]92, [char]47) }),
        (New-Object System.Text.UTF8Encoding($false)))

    $sep = [System.IO.Path]::PathSeparator   # ';' sous Windows, ':' sous Linux (conteneur d'analyse)
    $javaClasspath = "$ckjmClasspath$sep$backendClasspath$sep$(Join-Path $backendPath 'target\classes')"
    Write-Output "Measuring $($classFiles.Count) compiled com.rhconnect classes..."
    # La liste est donnee a java comme entree standard (fichier), sans pipeline PowerShell :
    # Windows PowerShell 5.1 ajoutait un BOM au debut du flux, le premier chemin devenait
    # introuvable (183 resultats pour 184 classes). stderr (avertissements CKJM) est garde a part.
    $toolErrorFile = Join-Path $temporaryDirectory 'ckjm-errors.txt'
    $process = Start-Process -FilePath 'java' -NoNewWindow -PassThru `
        -ArgumentList @('-Duser.language=en', '-Duser.country=US', '-cp', $javaClasspath, 'gr.spinellis.ckjm.MetricsFilter') `
        -RedirectStandardInput $classListFile -RedirectStandardOutput $toolOutputFile -RedirectStandardError $toolErrorFile
    $null = $process.Handle   # sans cela, ExitCode peut rester vide sous Windows PowerShell 5.1
    $process.WaitForExit()
    $javaExit = $process.ExitCode
    if ($javaExit -ne 0) {
        Get-Content -LiteralPath $toolOutputFile, $toolErrorFile | Select-Object -Last 30
        throw 'CKJM Extended execution failed.'
    }

    $records = @()
    foreach ($line in Get-Content -LiteralPath $toolOutputFile) {
        if ($line -match '^(?<class>com\.rhconnect\.[^\s]+)\s+\d+\s+\d+\s+\d+\s+(?<cbo>\d+)(?:\s|$)') {
            $records += [pscustomobject]@{
                Class = $Matches['class']
                CBO = [int]$Matches['cbo']
            }
        }
    }
    if ($records.Count -ne $classFiles.Count) {
        $measured = @($records | ForEach-Object { $_.Class })
        $missing = @($classFiles | ForEach-Object {
            $relative = $_.FullName.Substring($classesRoot.Length + 1).Replace('.class', '')
            'com.rhconnect.' + $relative.Replace([char]92, [char]46).Replace([char]47, [char]46)
        } | Where-Object { $measured -notcontains $_ })
        throw "Expected one CKJM result for each of $($classFiles.Count) class files; received $($records.Count). Missing: $($missing -join ', ')"
    }

    $aboveThreshold = @($records | Where-Object { $_.CBO -gt 9 } | Sort-Object -Property @{ Expression = 'CBO'; Descending = $true }, Class)
    $orderedRecords = @($records | Sort-Object Class)
    $values = @($records | ForEach-Object { $_.CBO } | Sort-Object)
    $sum = ($values | Measure-Object -Sum).Sum
    $average = [double]$sum / $values.Count
    if ($values.Count % 2 -eq 0) {
        $median = ($values[($values.Count / 2) - 1] + $values[$values.Count / 2]) / 2.0
    }
    else {
        $median = $values[[int][Math]::Floor($values.Count / 2)]
    }
    $maximum = $values[$values.Count - 1]
    $passed = $records.Count - $aboveThreshold.Count
    $percentage = ($passed / $records.Count * 100).ToString('0.0', [System.Globalization.CultureInfo]::InvariantCulture).Replace('.', ',')
    $averageText = $average.ToString('0.00', [System.Globalization.CultureInfo]::InvariantCulture).Replace('.', ',')
    $medianText = $median.ToString('0.00', [System.Globalization.CultureInfo]::InvariantCulture).Replace('.', ',')

    $csvRows = @('class,cbo,threshold_met')
    foreach ($record in $orderedRecords) {
        $csvRows += ('{0},{1},{2}' -f $record.Class, $record.CBO, ($record.CBO -le 9).ToString().ToLowerInvariant())
    }
    $report = @(
        ('# CBO - Couplage entre classes ({0})' -f $Ref),
        '',
        ('- **Reference mesuree :** `{2}`, commit `{0}`, tree `{1}`.' -f $commit, $tree, $Ref),
        '- **Famille :** Maintenabilite - Modularite (couplage).',
        '- **Preparation :** le tag est extrait dans un dossier temporaire avec `git archive`; le worktree Git du clone reste inchange.',
        '- **Outil :** CKJM Extended 2.11, analyse du bytecode compile; Java 17, Maven 3.10.2.',
        ('- **Configuration :** CKJM Extended `2.11` (SHA-256 `{0}`), BCEL `6.14.1`, Ant `1.10.18`, Commons Math `3.6.1`.' -f $expectedJarHash),
        '- **Perimetre :** toutes les classes compilees de `backend/target/classes/com/rhconnect/**`, classes internes comprises; tests et bibliotheques externes exclus comme sujets mesures.',
        '- **Commande :** `powershell -ExecutionPolicy Bypass -File scripts\mesures\modularite\cbo\ckjm-audit.ps1` (depuis la racine du depot).',
        ('- **Valeur exacte :** {0} classes conformes sur {1} (CBO <= 9), soit **{2} %**; {3} classes depassent le seuil.' -f $passed, $records.Count, $percentage, $aboveThreshold.Count),
        ('- **Distribution :** moyenne {0}; mediane {1}; maximum {2}.' -f $averageText, $medianText, $maximum),
        ('- **Interpretation :** le seuil provisoire de CBO <= 9 par classe est {0}.' -f $(if ($aboveThreshold.Count -eq 0) { 'respecte' } else { 'non respecte' })),
        ('- **Valeurs detaillees :** `{0}` contient le CBO exact de chaque classe mesuree.' -f (Get-RepoRelativePath $csvPath)),
        '',
        '## Classes au-dessus du seuil',
        '',
        '| Classe | CBO | Seuil |',
        '|---|---:|:---:|'
    )
    foreach ($record in $aboveThreshold) {
        $report += ('| `{0}` | {1} | depasse |' -f $record.Class, $record.CBO)
    }
    $report += @(
        '',
        '## CBO de toutes les classes mesurees',
        '',
        '| Classe | CBO | Seuil atteint |',
        '|---|---:|:---:|'
    )
    foreach ($record in $orderedRecords) {
        $status = if ($record.CBO -le 9) { 'oui' } else { 'non' }
        $report += ('| `{0}` | {1} | {2} |' -f $record.Class, $record.CBO, $status)
    }
    $report += @(
        '',
        'La synthese preexistante `docs/mesures/v0/resume.md` provient de CK 0.7.0 et non de CKJM Extended; ses valeurs ne sont pas substituees a cette mesure du protocole.',
        ''
    )

    New-Item -ItemType Directory -Force -Path (Split-Path $outputPath -Parent) | Out-Null
    New-Item -ItemType Directory -Force -Path (Split-Path $csvPath -Parent) | Out-Null
    [System.IO.File]::WriteAllLines($csvPath, [string[]]$csvRows, (New-Object System.Text.UTF8Encoding($true)))
    [System.IO.File]::WriteAllLines($outputPath, [string[]]$report, (New-Object System.Text.UTF8Encoding($false)))

    Write-Output ("CBO_CLASSES={0} COMPLIANT={1} ABOVE_9={2} MAX={3}" -f $records.Count, $passed, $aboveThreshold.Count, $maximum)
    Write-Output "Rapport : $outputPath"
    Write-Output "Valeurs : $csvPath"
}
finally {
    Remove-Item -LiteralPath $temporaryDirectory -Recurse -Force -ErrorAction SilentlyContinue
    if ($null -ne $baselineSnapshot) {
        Remove-Item -LiteralPath $baselineSnapshot.Directory -Recurse -Force -ErrorAction SilentlyContinue
    }
}
