# Correção v21.4 — caminhos dos containers de teste

Na v21.3, o serviço `tests` recebia `HOST_PROJECT_DIR` com o caminho absoluto do projeto no host. Os scripts tentavam verificar `frontend/` e `backend/` nesse mesmo caminho a partir de dentro do container `tests`. O caminho do host não está montado com esse nome dentro do container, então a verificação falhava antes de iniciar qualquer teste.

Na v21.4:

- A estrutura do projeto é validada pelo caminho interno montado no container (`ROOT_DIR`, normalmente `/project`).
- `HOST_PROJECT_DIR` é reservado ao caminho absoluto do host usado pelo Docker daemon nos bind mounts dos containers descartáveis.
- Os três scripts (frontend, backend e E2E) aplicam a mesma regra.
- A documentação explica a diferença entre o caminho interno do container e o caminho do host.

Esta correção elimina a falha de pré-validação observada na v21.3. A execução real de todos os testes ainda precisa ser confirmada no ambiente Docker do usuário.
