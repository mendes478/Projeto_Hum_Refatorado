#!/usr/bin/env bash
# Ative uma vez por clone:   git config core.hooksPath scripts/git-hooks

padroes='xkeysib-[A-Za-z0-9-]{20,}|xsmtpsib-[A-Za-z0-9-]{20,}|-----BEGIN [A-Z ]*PRIVATE KEY-----|(api[_-]?key|token|senha|password)["'"'"' ]*[:=]["'"'"' ]*[A-Za-z0-9_\-]{24,}'
# Ignora nomes de variáveis de configuração ("HUM_..."), que não são segredos.
achados="$(git diff --cached -U0 2>/dev/null | grep -E '^\+' | grep -v -E '^\+\+\+' | grep -E -i "$padroes" \
  | grep -v -E "[=:][\"' ]*HUM_[A-Z_]+[\"']?" | head -5)"

if [ -n "$achados" ]; then
  echo "BLOQUEADO: parece haver um segredo (chave de API, token ou senha) nos arquivos em stage:" >&2
  echo "$achados" | cut -c1-120 >&2
  echo "Mova o valor para o .env (variáveis HUM_*, ver .env.example) e tire-o do commit." >&2
  exit 1
fi
exit 0
