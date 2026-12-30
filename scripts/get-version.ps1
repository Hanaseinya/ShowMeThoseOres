param([Parameter(Mandatory)][string]$Text)
$matches = [regex]::Matches($Text, '(?m)^mod_version\s*=\s*([^\s#]+)\s*$')
if ($matches.Count -ne 1) { throw 'Expected exactly one mod_version' }
$value = $matches[0].Groups[1].Value
if ($value -notmatch '^[0-9]+\.[0-9]+\.[0-9]+(?:[-+][0-9A-Za-z.-]+)?$') { throw 'Invalid mod_version' }
return $value
