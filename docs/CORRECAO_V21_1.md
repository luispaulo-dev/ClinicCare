# ClinicCare v21.1 — correção do build e execução integrada de testes

## Defeito corrigido

O build da imagem frontend executa `npm run build`, que chama `tsc -b`. Como `tsconfig.json` inclui `src`, os arquivos `*.test.tsx` também são verificados pelo TypeScript. Em `AuthContext.test.tsx`, o mock profundo `vi.mocked(api)` não expunha corretamente os métodos de mock nas chamadas `mockResolvedValue` e `mockRejectedValue`.

A correção tipa cada função individualmente:

- `const getMock = vi.mocked(api.get)`
- `const postMock = vi.mocked(api.post)`

Todas as configurações e verificações dos mocks passam a usar essas referências.

## Bateria integrada

A inicialização normal (`docker compose up -d --build`) continua responsável somente por construir e iniciar os serviços. Testes não devem rodar dentro do processo da API ou do Nginx, porque são tarefas descartáveis, podem demorar e os testes de integração iniciam bancos próprios.

Para uma operação única, `scripts/start-and-test.sh`:

1. executa `docker compose up -d --build --wait`;
2. aguarda API e frontend saudáveis;
3. executa testes unitários, cobertura e build do frontend;
4. executa testes do backend com Testcontainers;
5. executa Playwright E2E;
6. mantém os containers da aplicação em execução e exibe o estado final.

Os testes de integração do backend usam banco descartável próprio e não removem o volume PostgreSQL persistente da aplicação.

## Limite de validação desta geração

A correção foi aplicada ao código-fonte e os scripts/arquivos de configuração foram revisados estaticamente. Não foi possível executar o build Docker nem a suíte completa neste ambiente de geração; a confirmação final deve ser feita no host Docker do usuário com `sudo bash scripts/start-and-test.sh`.
