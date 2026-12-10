# Massa de demonstração: referência e restauração controlada

## Como a referência é criada

Na primeira execução com `sudo bash scripts/start-demo.sh`, depois que API e banco passam nos healthchecks e Flyway termina as migrations, o script cria `backups/demo-baseline.dump`. Esse arquivo representa o estado do banco naquele momento e não é sobrescrito automaticamente.

Para que a referência seja realmente a massa original do MVP, faça a primeira execução com um banco vazio, sem alterações manuais ou dados reais. Em instalações que já possuem volume PostgreSQL, a referência capturada reflete o estado existente naquele primeiro uso do script.

## Restaurar a demonstração

```bash
sudo bash scripts/reset-demo.sh
```

O script exige digitar `RESTAURAR`. Antes de alterar o banco, gera um backup do banco atual em `backups/banco-antes-do-reset-AAAAmmdd-HHMMSS.dump`. Depois restaura a referência e inicia API e frontend novamente. A API revoga sessões antigas durante sua inicialização, por isso será necessário entrar novamente.

## O que é preservado e o que é restaurado

- **Restaurado:** dados PostgreSQL, incluindo registros de demonstração, usuários, agenda, prontuários, financeiro, configurações e convites.
- **Preservado:** cópia de segurança do estado do banco imediatamente anterior ao reset.
- **Não restaurado:** arquivos do volume `cliniccare_uploads` e dados do volume do pgAdmin. Esses volumes não são apagados; anexos criados após a referência podem permanecer como arquivos sem registro associado.

O reset substitui os dados no banco. Não é uma operação sem perda lógica: a segurança contra perda acidental vem do backup automático anterior e da possibilidade de restaurá-lo manualmente. Não use esse comando com dados clínicos reais. Faça backups coordenados de banco e anexos para qualquer retenção operacional.

## Voltar ao estado anterior

Consulte `docs/OPERACAO.md` para restaurar o dump `banco-antes-do-reset-*.dump` correspondente. A restauração também substitui o banco atual; confirme o nome do arquivo antes de executá-la.

## Proteção dos arquivos

Os dumps ficam em `backups/`, ignorados pelo Git. Não envie essa pasta em ZIPs ou repositórios: mesmo bancos de demonstração podem conter dados inseridos durante testes.
