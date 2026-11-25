# ClinicCare v14.2 — sessão após reinicialização e tema de autenticação

## O que foi corrigido

### 1. Sessão encerrada ao reiniciar/recriar a API

- Cada processo da API recebe um `instanceId` aleatório.
- O identificador é incluído nos novos JWTs; tokens emitidos pelo processo anterior não autenticam no processo atual, mesmo que `JWT_SECRET` permaneça igual.
- A API revoga os refresh tokens existentes durante a inicialização.
- O endpoint público `GET /api/auth/instance` informa somente o identificador da instância atual.
- Antes de restaurar uma sessão salva, o frontend compara esse identificador com o armazenado no navegador. Se mudou, limpa access token, refresh token, usuário e clínica e mantém o usuário na tela de login.
- Tokens inválidos ou de uma execução anterior resultam em HTTP 401. HTTP 403 continua representando uma operação sem permissão, em vez de ser usado para falha de autenticação.

**Os dados da aplicação não são removidos.** O ajuste encerra sessões; não apaga registros, usuários, pacientes, prontuários, anexos, financeiro ou volumes PostgreSQL.

### 2. Tema em login e cadastro

- Login e cadastro agora aplicam a preferência `cliniccare.theme` antes de exibir a tela.
- O seletor claro/escuro também aparece nas telas públicas.
- A escolha é salva na mesma chave já usada pelo sistema e continua ativa depois do login.
- O layout de autenticação ganhou estilos próprios para desktop, tablet e celular, em ambos os temas.

### 3. Massa de demonstração

A relação de contas, senhas e papéis está em `docs/ACESSOS_DEMO_V14.md`. As contas são criadas pelas migrations V4 e V10. O Flyway precisa aplicar a V10 no banco para criar a segunda clínica e os colaboradores adicionais.

## Verificações realizadas nesta revisão

- 12 arquivos TypeScript/TSX passaram pela transpilação sintática do TypeScript sem erros de sintaxe.
- `tsc --noEmit` não pôde concluir a verificação de tipos porque as dependências do frontend não estão instaladas neste ambiente; `npm install` excedeu o limite de execução disponível.
- O build Maven/Java e a execução real do Docker/PostgreSQL não foram executados neste ambiente.
- Foi adicionado teste unitário `JwtInstanceIsolationTest` para verificar que um JWT emitido por uma instância da API é recusado por outra instância.

## Como aplicar

Na pasta do projeto:

```bash
sudo docker compose up -d --build --force-recreate
sudo docker compose ps
sudo docker compose logs --tail=150 api frontend
```

Não execute `docker compose down -v` para aplicar esta atualização. Isso removeria volumes persistentes e não é necessário para encerrar sessões antigas.
