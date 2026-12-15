# Segurança — ClinicCare

## Versões suportadas

O ClinicCare ainda está em fase de MVP. Correções de segurança são
aplicadas na branch principal e nas versões mais recentes publicadas.

## Como reportar uma vulnerabilidade

Não abra issue pública com detalhes exploráveis. Envie um relatório
privado ao mantenedor pelo GitHub (Security → Report a vulnerability),
descrevendo impacto, passos de reprodução e versão afetada. Dados reais
de pacientes nunca devem ser incluídos em um relatório.

## Ambiente de demonstração

As credenciais em `CREDENCIAIS_DE_TESTE.txt` são fictícias, existem
apenas na massa de dados de demonstração local
(`DEMO_SEED_ENABLED=true`) e não correspondem a nenhum domínio ou
serviço real. Nunca exponha uma instalação de demonstração na internet
e nunca use dados reais de saúde em ambiente de demonstração.

Fora da demonstração, os padrões são seguros: seed desligado,
simulação de pagamento desligada e Swagger desligado. Segredos reais
vivem apenas no `.env` local ou no gerenciador de segredos do servidor
e nunca são versionados.
