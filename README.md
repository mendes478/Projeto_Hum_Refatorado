# HUM Comunicação

Sistema de comunicação interna do Hospital Universitário Regional de Maringá (HUM). Permite
importar contatos, segmentar o público, enviar newsletters por **e-mail (Brevo)** e **WhatsApp (InChats/ZapSac)**,
agendar envios, acompanhar métricas (aberturas, cliques, horário de pico, links mais clicados)
e exportar relatórios em PDF/Excel, respeitando a LGPD (opt-out em toda mensagem).

Disciplina Laboratório de Computação Aplicada — DIN/UEM, 2026, equipe 4.
Requisitos: [`docs/requisitos.md`](docs/requisitos.md)

Refatoração (Construção de Software, 9793/02): [`docs/trabalho-refatoracao/relatorio.pdf`](docs/trabalho-refatoracao/relatorio.pdf)

## Rodar em 1 minuto (sem Docker, sem DB2)

Precisa só de **JDK 11+** e **Maven**.

```bash
mvn -q test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=com.empresa.humcomunicacao.ServidorLocal
```

Abra <http://localhost:8080> e entre com **admin@hum.local / hum@2026**. O banco é um H2 em
arquivo na pasta `.hum-local/` (os dados continuam ao reiniciar; apague a pasta para começar do
zero). Na primeira subida, se existir um `contatos.csv` na raiz (cabeçalho `nome;telefone;email;segmento`),
ele é importado. Com `HUM_INCHATS_TOKEN` e/ou `HUM_BREVO_API_KEY` no `.env` da raiz, os envios saem
de verdade; sem eles, ficam simulados. Na tela Início, o botão **Testar** de cada canal manda uma
mensagem avulsa. Porta ocupada? Use `-DHUM_PORTA=8081`. Pela IDE: rode a classe `ServidorLocal`
(em `src/test/java`). `.env`, `contatos.csv` e `.hum-local/` não vão para o Git.

## Rodar como na entrega (Docker + DB2)

```bash
cp .env.example .env        # preencha HUM_INCHATS_TOKEN, HUM_BREVO_API_KEY etc.
docker compose up -d --build
```

O app sobe em <http://localhost:8080> mesmo com o DB2 ainda iniciando (ele espera o banco em
segundo plano). Na primeira subida são criados os segmentos padrão e a conta definida em
`HUM_ADMIN_EMAIL`/`HUM_ADMIN_SENHA`.

Iteração rápida: `mvn clean package && docker compose up -d --build site`.

## Implantação

Passo a passo completo em [`docs/implantacao.md`](docs/implantacao.md). Em resumo:

1. **Subir:** servidor com Docker e Docker Compose; `cp .env.example .env`, preencher e `docker compose up -d --build`.
   O compose já traz o DB2 e as tabelas são criadas na primeira subida, sem scripts SQL.
2. **Chaves:** `HUM_BREVO_API_KEY` e remetente (e-mail), `HUM_INCHATS_TOKEN` (WhatsApp). Sem elas, o envio fica simulado.
3. **Endereço público:** `HUM_URL_BASE` com HTTPS (domínio do HUM ou túnel fixo da Cloudflare). Ele fica gravado nos
   links das mensagens, então não pode mudar depois que os envios começarem.
4. **Segurança:** antes da primeira subida, troque `HUM_ADMIN_SENHA` e `HUM_DB_SENHA`. O `.env` nunca vai para o Git.
5. **Backup:** os dados ficam no volume `db2_data`; `docker compose down -v` apaga o banco.

## Configuração

Tudo por variáveis de ambiente `HUM_*` (ou `-DHUM_*=` na JVM) — lista completa e comentada em
[`.env.example`](.env.example). **Nenhuma chave vai para o código ou para o Git.**

| Variável | Para quê |
| --- | --- |
| `HUM_DB_URL`, `HUM_DB_USUARIO`, `HUM_DB_SENHA` | Banco (padrão: DB2 do docker compose) |
| `HUM_URL_BASE` | Endereço público, usado nos links de descadastro e de rastreio, na versão web da newsletter e nas imagens do e-mail e do WhatsApp |
| `HUM_BREVO_API_KEY` (`xkeysib-…`), `HUM_BREVO_REMETENTE_EMAIL` | E-mail real pelo Brevo e métricas de abertura/clique (sem eles: simulado) |
| `HUM_INCHATS_TOKEN` (`mcp_…`) | WhatsApp real pela InChats/ZapSac (sem ele: simulado) |
| `HUM_COTA_DIARIA_EMAIL` | Cota diária do plano Brevo, mostrada no Início |
| `HUM_TUNEL_TOKEN` | Túnel fixo da Cloudflare para o endereço público (o túnel provisório é `scripts/tunel.sh`) |

## Testes

```bash
mvn -B verify
```

Roda os testes de serviço com H2 (modo DB2), os de Brevo/InChats com um HTTP falso e um teste de
fumaça que sobe o Tomcat embutido e abre todas as telas ZUL.

Ative também o bloqueio de segredos no commit (uma vez por clone):
`git config core.hooksPath scripts/git-hooks`

## Stack

Java 11 · ZK 10 CE (MVVM) · Bootstrap 5 e GrapesJS (WebJars) · Hibernate 6 / JPA 3 · DB2 (H2 nos testes) ·
Tomcat 10.1 · Brevo API · InChats · Apache POI · OpenPDF · JUnit 5.

## Estrutura

```
src/main/java/com/empresa/humcomunicacao/
  model/        entidades JPA (Contato, Segmento, Conta, Notificacao, Campanha, Envio, EventoEnvio, ImagemEmail)
  dao/          Dao (conexão e transações) + ContatoDAO, CampanhaDAO, ContaDAO, ImagemEmailDAO
  service/      ContatoService, CampanhaService, ContaService, Agendador, Disparo, EnvioTeste, Metricas, ResumoMetricas, SincronizacaoEventos, LayoutEmail, NewsletterWeb, ImagemEmailService
    importacao/ leitura de CSV e Excel, validação das linhas e gravação dos contatos
    mensagem/   montagem da mensagem de cada canal
    relatorio/  dados do relatório e exportação em PDF e Excel
  integracao/   CanalEnvio (contrato, simulado e cliente HTTP), FonteEventos (métricas do provedor), Brevo, InChats
  util/         Config, Util (validações e formatos), Sessao, Inicializacao
  web/          filtro de login, link rastreado (/r/<token>), versão web da newsletter (/newsletter/<token>) e imagens (/imagens-email/)
  viewmodel/    uma ViewModel por tela (os modais ficam dentro da tela)
src/main/webapp/
  login.zul · redefinirSenha.zul · descadastro.zul   (públicos)
  index.zul (Início) · zul/contatos.zul · zul/campanha.zul · zul/campanhas.zul · zul/relatorios.zul
  zul/sidebar.zul · zul/cabecalho.zul                 (menu, notificações e conta)
  editor/ · js/editor-email.js                        (editor visual de e-mail, aberto pela tela de campanha)
```

## IDE

Qualquer IDE com Maven (IntelliJ, VS Code, Eclipse, NetBeans 12+). Os arquivos de controle das
IDEs já estão no `.gitignore`.

> Os nomes e telefones dos mocks do Figma são placeholders de design: não use em seeds, testes
> ou documentação. Contatos reais ficam só no `contatos.csv` local.
