# Verifica que el equipo esté listo ANTES de abrir el formulario del reto (Windows / PowerShell).
$fallos = 0
function Ok($m)   { Write-Host "  [OK]    $m" -ForegroundColor Green }
function Falta($m){ Write-Host "  [FALTA] $m" -ForegroundColor Red; $script:fallos++ }
function Has($c)  { [bool](Get-Command $c -ErrorAction SilentlyContinue) }

Write-Host "== Herramientas =="
if (Has java)   { Ok ("Java: " + (cmd /c "java -version 2>&1" | Select-Object -First 1)) } else { Falta "Java 21+ (JDK)" }
if (Has mvn)    { Ok "Maven" } else { Write-Host "  [INFO]  Maven global no encontrado (se puede usar mvnw.cmd)" }
if (Has git)    { Ok (git --version) } else { Falta "Git" }
if (Has docker) { Ok (docker --version) } else { Falta "Docker Desktop" }
docker compose version *> $null; if ($LASTEXITCODE -eq 0) { Ok "Docker Compose v2" } else { Falta "Docker Compose v2" }
if (Has claude) { Ok "Claude Code" } else { Falta "Claude Code CLI (npm i -g @anthropic-ai/claude-code)" }

Write-Host "== Docker =="
docker info *> $null; if ($LASTEXITCODE -eq 0) { Ok "Daemon corriendo" } else { Falta "Docker Desktop apagado" }

Write-Host "== Contenedores =="
foreach ($c in @("pt-mysql","pt-redis")) {
  $st = docker inspect -f "{{.State.Health.Status}}" $c 2>$null
  if ($st -eq "healthy") { Ok "$c healthy" } else { Falta "$c ($st) -> docker compose up -d" }
}
docker exec pt-mysql mysql -uapp -papp -e "SELECT 1" app *> $null; if ($LASTEXITCODE -eq 0) { Ok "Login MySQL app/app" } else { Falta "Login MySQL app/app" }

Write-Host "== Puerto 8080 =="
if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { Falta "Puerto 8080 ocupado" } else { Ok "Puerto 8080 libre" }

Write-Host ""
if ($fallos -eq 0) { Write-Host "LISTO para iniciar la prueba." -ForegroundColor Green } else { Write-Host "Hay $fallos pendiente(s)." -ForegroundColor Yellow }
