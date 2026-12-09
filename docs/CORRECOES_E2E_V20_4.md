# Ajustes dos testes E2E — base v20.4

Esta revisão corrige dois seletores dos testes Playwright identificados na execução da v20.4.

## Portal do paciente

A massa de demonstração cadastra a segunda clínica com o nome `Clínica Horizonte ClinicCare`. O teste procurava selecionar a opção pelo rótulo abreviado `Clínica Horizonte`, o que dependia de correspondência exata. Agora o teste localiza a opção pelo texto parcial e seleciona pelo identificador (`value`) do tenant. A aplicação e o endpoint de alternância não foram alterados.

## Navegação do perfil de apoio

O teste anterior procurava links em toda a página. O link do perfil no cabeçalho possui o texto acessível `Equipe de apoio · Meu perfil`, então a busca global podia interpretar incorretamente esse link como o item do menu `Equipe`. Agora as verificações de perfis internos ficam limitadas ao menu lateral `.side-nav`. Para paciente, é verificada a ausência desse menu, pois o portal usa um cabeçalho próprio.

## Escopo

As alterações são exclusivamente nos testes E2E e nesta documentação. Não modificam autenticação, permissões, dados, migrations ou regras funcionais da aplicação.

A execução local da suíte Playwright deve ser repetida para confirmar os resultados no ambiente Docker do projeto.


## Empacotamento independente e Compose estável

O pacote completo pode ser extraído em uma pasta nova. O Compose declara um nome fixo de projeto (`cliniccare_v20_4_e2e_cors`) e nomes fixos para os volumes persistentes, portanto o caminho/nome da pasta não altera a identidade dos recursos Docker. Para atualizar, execute `sudo docker compose up -d --build --force-recreate` na pasta recém-extraída. Os volumes são reutilizados sem `down -v`; não remova nem faça prune dos volumes.
