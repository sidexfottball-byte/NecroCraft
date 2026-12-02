$ErrorActionPreference = 'Stop'
$localJdk = Join-Path $env:USERPROFILE '.gemini/antigravity/scratch/jdk8/jdk8u512-b09'
if (!$env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $localJdk 'bin/javac.exe'))) {
    $env:JAVA_HOME = $localJdk
}
if ($env:JAVA_HOME) {
    $env:Path = "$(Join-Path $env:JAVA_HOME 'bin');$env:Path"
}

$claude = Get-Command claude.exe, claude.cmd -ErrorAction SilentlyContinue | Select-Object -First 1
$localCli = Join-Path $PSScriptRoot 'build/claude-code/node_modules/.bin/claude.cmd'
if ($claude) {
    $launcher = $claude.Source
} elseif (Test-Path -LiteralPath $localCli) {
    $launcher = $localCli
} else {
    throw 'Claude Code CLI is missing. Run: npm.cmd install --prefix build/claude-code --no-audit --no-fund @anthropic-ai/claude-code'
}

Push-Location -LiteralPath $PSScriptRoot
try {
    & $launcher @args
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
