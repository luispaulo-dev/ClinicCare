# Operação e manutenção

## Variáveis de ambiente

| Variável | Uso |
|---|---|
| `POSTGRES_PASSWORD` | Senha do usuário proprietário do banco/migrations. |
| `APP_DB_PASSWORD` | Senha do papel de runtime `cliniccare_app`. A mesma variável é usada no bootstrap inicial do banco e no datasource da API. |
| `JWT_SECRET` | Segredo HMAC com pelo menos 32 bytes. Use segredo aleatório longo. |
| `FRONTEND_URL` | Origem autorizada pelo CORS. |
| `PGADMIN_EMAIL`, `PGADMIN_PASSWORD` | Credenciais locais do pgAdmin. |
| `SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD`, `SUPER_ADMIN_NAME` | Bootstrap opcional de `SUPER_ADMIN`; senha mínima de 14 caracteres. |

O script `initdb/01-app-role.sh` roda somente na primeira inicialização do volume PostgreSQL. Se mudar `APP_DB_PASSWORD` depois que o volume já foi criado, atualize também a senha diretamente no banco ou recrie o volume (o que apaga todos os dados).

## Logs

```bash
docker compose logs --tail=200 api
docker compose logs -f db
docker compose logs -f frontend
```

## Backup e restauração local

Backup lógico:

```bash
docker compose exec -T db pg_dump -U cliniccare -d cliniccare -Fc > cliniccare-$(date +%F).dump
```

Restauração (apaga/substitui objetos do banco de destino):

```bash
cat cliniccare-AAAA-MM-DD.dump | docker compose exec -T db pg_restore -U cliniccare -d cliniccare --clean --if-exists
```

Os anexos são mantidos no volume `cliniccare_uploads`; copie também esse volume com o procedimento de backup adequado ao host. Um backup consistente precisa coordenar banco e arquivos. Faça ensaio de restauração antes de depender do backup.

## Reset da demonstração

Prefira o reset controlado do banco, que faz backup automático antes de restaurar a massa de referência:

```bash
sudo bash scripts/reset-demo.sh
```

O reset total abaixo é destrutivo e remove também anexos e dados do pgAdmin.

## Reset total local

```bash
docker compose down -v
docker compose up -d --build
```

**Atenção:** `down -v` elimina banco, anexos e dados do pgAdmin.

## Troubleshooting

- **API não inicia:** veja `docker compose logs -f api`; confira conexão com banco, segredo JWT de no mínimo 32 bytes e migrações.
- **Erro de senha no PostgreSQL:** confira `POSTGRES_PASSWORD` e `APP_DB_PASSWORD`. Lembre-se de que scripts `initdb` não rodam novamente em volumes existentes.
- **Frontend não encontra API:** confirme que a API está saudável e que o proxy Nginx aponta para o serviço `api` na rede Compose.
- **Uploads falham:** confira o volume `cliniccare_uploads`, permissões do diretório `/app/uploads` e limite de 15 MB.
- **Swagger:** `http://localhost:8080/swagger-ui/index.html`.

## Atualizações

Faça backup do banco e dos anexos antes de atualizar a imagem. As migrações Flyway são versionadas; não altere migrations que já foram aplicadas em ambientes com dados. Crie uma nova migration sequencial (por exemplo, `V6__...sql`, `V7__...sql`) sem alterar migrations já aplicadas.
