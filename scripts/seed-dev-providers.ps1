<#
.SYNOPSIS
  Tesztrendelőket hoz létre a helyi (docker compose) adatbázisban, vagy törli őket.

.DESCRIPTION
  16 közzétett rendelő 10 településen, különböző ellátáskategóriákkal, a következő 14 nap hétköznapjaira szabad
  időpontokkal és néhány véleménnyel. Újrafuttatható: a korábbi tesztrendelőket előbb törli, és az időpontokat
  a mai naptól számolja újra. Csak a @seed.example.test címmel jelölt adatokat érinti; a többi adat megmarad.
  A futó backendet nem kell újraindítani.

.EXAMPLE
  .\scripts\seed-dev-providers.ps1          # létrehozás / frissítés
  .\scripts\seed-dev-providers.ps1 -Remove  # törlés
#>
param([switch]$Remove)

# A docker az állapotüzeneteit a stderr-re írja; PowerShell 5.1-ben ez "Stop" mellett hibának látszana,
# ezért a hibát a kilépési kódból ismerjük fel.
$root = Split-Path $PSScriptRoot -Parent
$compose = Join-Path $root 'compose.yaml'

# A fájlokat bemásoljuk a konténerbe: a PowerShell 5.1 csővezetéke nem UTF-8, az ékezetek elromlanának.
foreach ($file in 'seed-dev-providers.sql', 'remove-dev-providers.sql') {
  docker compose -f $compose cp (Join-Path $PSScriptRoot $file) "postgres:/tmp/$file"
  if ($LASTEXITCODE -ne 0) { throw "Nem sikerült bemásolni: $file. Fut a postgres? (docker compose up -d postgres)" }
}

$script = if ($Remove) { '/tmp/remove-dev-providers.sql' } else { '/tmp/seed-dev-providers.sql' }
docker compose -f $compose exec -T postgres psql -U booking -d booking -v ON_ERROR_STOP=1 -q --single-transaction -f $script
if ($LASTEXITCODE -ne 0) { throw 'Az SQL-szkript hibával állt le; az adatbázis nem változott.' }

if ($Remove) { Write-Host 'A tesztrendelők törölve.' } else { Write-Host 'Kész: a tesztrendelők a keresőben és az ajánlásnál is megjelennek.' }
