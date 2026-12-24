function New-BaselineSnapshot {
    param(
        [Parameter(Mandatory = $true)]
        [string]$RepositoryRoot,
        [Parameter(Mandatory = $true)]
        [string]$Name,
        # Revision mesuree ; commit et arbre verifies seulement pour v0-baseline.
        [string]$Ref = 'v0-baseline'
    )

    $baselineCommit = '2106a2643b73131429f26b3bb826d80cd95fee56'
    $baselineTree = '8a378e5cdf027fa7ad33b008ca412c07fd749771'
    $commit = (& git -C $RepositoryRoot rev-parse "$Ref^{commit}").Trim()
    if ($LASTEXITCODE -ne 0) { throw "Unable to resolve $Ref. Fetch repository tags and retry." }
    $tree = (& git -C $RepositoryRoot rev-parse "$Ref^{tree}").Trim()
    if ($LASTEXITCODE -ne 0) { throw "Unable to resolve the $Ref tree." }
    if ($Ref -eq 'v0-baseline' -and ($commit -ne $baselineCommit -or $tree -ne $baselineTree)) {
        throw "Wrong baseline tag: expected $baselineCommit ($baselineTree), found $commit ($tree)."
    }

    $directory = Join-Path $env:TEMP ("rhconnect-{0}-baseline-{1}" -f $Name, [guid]::NewGuid().ToString('N'))
    $sourcePath = Join-Path $directory 'source'
    $archivePath = Join-Path $directory 'baseline.tar'
    try {
        New-Item -ItemType Directory -Force -Path $sourcePath | Out-Null
        & git -C $RepositoryRoot archive --format=tar "--output=$archivePath" $commit
        if ($LASTEXITCODE -ne 0) { throw 'Unable to archive the v0-baseline source.' }
        & tar -xf $archivePath -C $sourcePath
        if ($LASTEXITCODE -ne 0) { throw 'Unable to extract the temporary v0-baseline source.' }
        if (-not (Test-Path -LiteralPath (Join-Path $sourcePath 'backend\pom.xml'))) {
            throw 'The extracted v0-baseline source is incomplete.'
        }
        Remove-Item -LiteralPath $archivePath -Force

        return [pscustomobject]@{
            Directory = $directory
            SourcePath = $sourcePath
            Commit = $commit
            Tree = $tree
        }
    }
    catch {
        Remove-Item -LiteralPath $directory -Recurse -Force -ErrorAction SilentlyContinue
        throw
    }
}
