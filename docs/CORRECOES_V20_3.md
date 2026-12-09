# Correções v20.3 — resultado da integração PostgreSQL

## O que a execução v20.2 provou

- O runner Maven acessa o Docker Engine pela rede host.
- Ryuk inicia e conecta.
- PostgreSQL 16.16 sobe em container descartável.
- Flyway valida e aplica as 18 migrations.
- Os 30 testes unitários passam.

## Correções realizadas

### 1. Respostas HTTP de autenticação

`AuthService` lança `ResponseStatusException(HttpStatus.UNAUTHORIZED, ...)` para credenciais inválidas. Como o `ApiExceptionHandler` só tinha um handler genérico para `Exception`, uma falha esperada de login era convertida em HTTP 500. A v20.3 adiciona handler específico para preservar o status e a mensagem controlada.

### 2. Recorrência semanal

`Instant` não suporta `ChronoUnit.WEEKS` em `plus(long, TemporalUnit)`. A criação de agendamentos recorrentes falhava com `UnsupportedTemporalTypeException`. A API agora usa `Duration.ofDays(7L * occurrenceIndex)`. O teste de integração cria duas ocorrências e confere a diferença de sete dias.

### 3. Teste multi-clínica

O matcher foi trocado para uma verificação de quantidade, evitando acoplamento à classe concreta usada pelo JsonPath para representar arrays.

### 4. Teste de permissão financeira

O cenário de Coordenação agora envia um DTO válido; assim, a validação de entrada não interrompe a requisição antes que a autorização `FINANCE_WRITE` seja avaliada.

## Próxima execução

Na raiz do projeto:

```bash
sudo bash scripts/test-backend-docker.sh
```

Critério de aceite: `BUILD SUCCESS`, zero failures, zero errors e zero skipped. Se falhar, guardar o relatório `backend/target/surefire-reports/` e o log integral.

## Limite

As correções foram feitas por análise do log de execução e do código-fonte. A v20.3 não foi executada neste ambiente. Só a nova execução local pode confirmar o resultado.
